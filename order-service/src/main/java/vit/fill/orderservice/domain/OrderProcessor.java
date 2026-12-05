package vit.fill.orderservice.domain;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import vit.fill.commonlibs.game.GameDto;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import vit.fill.commonlibs.order.*;
import vit.fill.commonlibs.payment.*;
import vit.fill.orderservice.domain.db.*;
import vit.fill.orderservice.external.GameHttpClient;
import vit.fill.orderservice.external.PaymentHttpClient;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;

@Service
@RequiredArgsConstructor
public class OrderProcessor {
    private final OrderEntityRepository repository;
    private final PaymentHttpClient paymentHttpClient;
    private final GameHttpClient gameHttpClient;
    private final OrderEntityMapper mapper;

    @Transactional
    public OrderDto create(CreateOrderRequestDto request) {
        var ids = new HashSet<Long>();
        for (var item : request.games()) {
            if (!ids.add(item.gameId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate game: " + item.gameId());
            }
        }
        var order = mapper.toEntity(request);
        order.setOrderStatus(OrderStatus.PENDING_PAYMENT);
        BigDecimal total = BigDecimal.ZERO;
        for (var item : order.getGames()) {
            var game = getGame(item.getGameId());
            if (game == null || !item.getGameId().equals(game.id()) || game.price() == null
                    || game.price().signum() <= 0 || game.price().scale() > 2) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid catalog response");
            }
            item.setPriceAtPurchase(game.price().setScale(2, RoundingMode.UNNECESSARY));
            total = total.add(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        order.setTotalAmount(total);
        return mapper.toOrderDto(repository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderDto get(Long id) {
        return mapper.toOrderDto(repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id)));
    }

    @Transactional
    public OrderDto processPayment(OrderPaymentRequest request) {
        var order = lockOrder(request.orderId());
        if (order.getOrderStatus() != OrderStatus.PENDING_PAYMENT) {
            if (order.getPaymentId() != null && order.getPaymentMethod() == request.paymentMethod()) {
                return mapper.toOrderDto(order);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order cannot be paid in its current state");
        }
        CreatePaymentResponseDto payment;
        try {
            payment = paymentHttpClient.createPayment(new CreatePaymentRequestDto(
                    order.getId(), request.paymentMethod(), order.getTotalAmount()));
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment service unavailable", ex);
        }
        if (payment == null || payment.paymentId() == null || !order.getId().equals(payment.orderId())
                || payment.paymentMethod() != request.paymentMethod() || payment.totalAmount() == null
                || order.getTotalAmount().compareTo(payment.totalAmount()) != 0
                || (payment.paymentStatus() != PaymentStatus.PAYMENT_SUCCEEDED
                    && payment.paymentStatus() != PaymentStatus.PAYMENT_FAILED)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid payment response");
        }
        order.setPaymentId(payment.paymentId());
        order.setPaymentMethod(payment.paymentMethod());
        order.setOrderStatus(payment.paymentStatus() == PaymentStatus.PAYMENT_SUCCEEDED
                ? OrderStatus.PAID : OrderStatus.PAYMENT_FAILED);
        order.setPaymentEventPublished(false);
        // No network publication before the database commit. A scheduled publisher reads PAID rows.
        return mapper.toOrderDto(repository.save(order));
    }

    @Transactional
    public void processDeliveryAssigned(DeliveryAssignedEvent event) {
        var order = lockOrder(event.orderId());
        if (order.getOrderStatus() == OrderStatus.DELIVERY_ASSIGNED
                || order.getOrderStatus() == OrderStatus.DELIVERED) {
            return;
        }
        if (order.getOrderStatus() != OrderStatus.PAID) {
            throw new IllegalStateException("Delivery requires a paid order: " + event.orderId());
        }
        if (event.courierName() == null || event.courierName().isBlank()
                || event.etaMinutes() == null || event.etaMinutes() <= 0) {
            throw new IllegalArgumentException("Invalid delivery assignment");
        }
        order.setCourierName(event.courierName());
        order.setEtaMinutes(event.etaMinutes());
        order.setOrderStatus(OrderStatus.DELIVERY_ASSIGNED);
        repository.save(order);
    }

    private OrderEntity lockOrder(Long id) {
        return repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
    }

    private GameDto getGame(Long id) {
        try {
            return gameHttpClient.get(id);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown game: " + id);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalog unavailable", ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalog unavailable", ex);
        }
    }
}
