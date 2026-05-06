package vit.fill.orderservice.domain;

import lombok.extern.slf4j.Slf4j;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import org.springframework.beans.factory.annotation.Value;
import vit.fill.commonlibs.payment.CreatePaymentResponseDto;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import vit.fill.commonlibs.order.CreateOrderRequestDto;
import vit.fill.commonlibs.payment.PaymentStatus;
import vit.fill.orderservice.domain.db.*;
import vit.fill.orderservice.external.PaymentHttpClient;
import vit.fill.commonlibs.order.OrderStatus;
import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;
import vit.fill.commonlibs.payment.CreatePaymentRequestDto;

@Slf4j
@RequiredArgsConstructor
@Service
public class OrderProcessor {

    private final OrderEntityRepository repository;
    private final PaymentHttpClient paymentHttpClient;
    private final OrderEntityMapper orderEntityMapper;
    private final KafkaTemplate<Long, OrderPaidEvent> kafkaTemplate;

    @Value("${order-paid-topic}")
    private String orderPaidTopic;

    public OrderEntity create(CreateOrderRequestDto requestDto) {

        var entity = orderEntityMapper.toEntity(requestDto);
        entity.setOrderStatus(OrderStatus.PENDING_PAYMENT);
        calculationForPayment(entity);

        return repository.save(entity);
    }


    public OrderEntity getOrderOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Not found entity by id = %s".formatted(id) ));
    }

    private void calculationForPayment(
            OrderEntity entity
    ) {
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderGameEntity game: entity.getGames()){
            var randomPrice = ThreadLocalRandom.current().nextDouble(1000, 4000);
            game.setPriceAtPurchase(BigDecimal.valueOf(randomPrice));

            totalAmount = game.getPriceAtPurchase()
                    .multiply(BigDecimal.valueOf(game.getQuantity()))
                    .add(totalAmount);
        }
        entity.setTotalAmount(totalAmount);
    }

    public OrderEntity processPayment(
            OrderPaymentRequest request
    ){
        var entity = getOrderOrThrow(request.orderId());

        if (!entity.getOrderStatus().equals(OrderStatus.PENDING_PAYMENT)){
            throw new IllegalArgumentException("Order must be status PENDING_PAYMENT");
        }

        var pay = paymentHttpClient.createPayment(
                CreatePaymentRequestDto.builder()
                .orderId(request.orderId())
                .paymentMethod(request.paymentMethod())
                .totalAmount(entity.getTotalAmount())
                .build()
        );

        var status = pay.paymentStatus().equals(PaymentStatus.PAYMENT_SUCCEDED)
                ? OrderStatus.PAID
                : OrderStatus.PAYMENT_FAILED;

        entity.setOrderStatus(status);
        sendOrderPaidEvent(entity, pay);
        return repository.save(entity);
    }

    private void sendOrderPaidEvent(
            OrderEntity entity,
            CreatePaymentResponseDto pay
    ) {
        kafkaTemplate.send(
                orderPaidTopic,
                entity.getId(),
                OrderPaidEvent.builder()
                        .orderId(entity.getId())
                        .address(entity.getAddress())
                        .paymentId(pay.paymentId())
                        .totalAmount(pay.totalAmount())
                        .paymentMethod(pay.paymentMethod())
                        .build()
        ).thenAccept( result -> {
            log.info("Order paid event sent: id = {}", entity.getId());
        });
    }


    public void processDeliveryAssigned(
            DeliveryAssignedEvent event
    ) {
        var order = getOrderOrThrow(event.orderId());

        if (!order.getOrderStatus().equals(OrderStatus.PAID)){
            processIncorrectDeliveryState(order);
        }
        log.info("delivery event: {}", event);
        log.info("order which found by eventId: {}", order);
        order.setOrderStatus(OrderStatus.DELIVERY_ASSIGNED);
        order.setCourierName(event.courierName());
        order.setEtaMinutes(event.etaMinutes());
        log.info("order which found by eventId: {}", order);

        repository.save(order);

        log.info("Order delivery assigned processed: orderId = {}", order.getId());
    }

    private void processIncorrectDeliveryState(OrderEntity order) {

        if (order.getOrderStatus().equals(OrderStatus.DELIVERY_ASSIGNED)){
            log.info("Order delivery already processed: id = {}", order.getId());
        } else {
            log.error("Order have incorrect state id = {}", order.getId());
        }

    }
}
