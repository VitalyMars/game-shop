package vit.fill.orderservice.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;
import vit.fill.commonlibs.game.GameDto;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import vit.fill.commonlibs.order.*;
import vit.fill.commonlibs.payment.*;
import vit.fill.orderservice.domain.db.*;
import vit.fill.orderservice.external.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderProcessorTest {
    @Mock OrderEntityRepository repository;
    @Mock PaymentHttpClient payments;
    @Mock GameHttpClient catalog;
    OrderProcessor service;

    @BeforeEach
    void setUp() {
        service = new OrderProcessor(repository, payments, catalog, new OrderEntityMapperImpl());
    }

    @Test
    void createsPendingOrderWithCatalogPricesAndQuantities() {
        when(catalog.get(1L)).thenReturn(new GameDto(1L, "Portal", new BigDecimal("999.90"), "Puzzle"));
        when(catalog.get(2L)).thenReturn(new GameDto(2L, "Hades", new BigDecimal("1500.00"), "Action"));
        when(repository.save(any())).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            order.setId(42L);
            return order;
        });

        var result = service.create(new CreateOrderRequestDto(7L, "Kazan",
                List.of(new OrderGameRequestDto(1L, 2L), new OrderGameRequestDto(2L, 1L))));

        assertThat(result.totalAmount()).isEqualByComparingTo("3499.80");
        assertThat(result.orderStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(result.games()).hasSize(2);
        var captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getGames()).allSatisfy(item ->
                assertThat(item.getOrder()).isSameAs(captor.getValue()));
    }

    @Test
    void rejectsDuplicateGameIdsBeforeCallingOtherServices() {
        var request = new CreateOrderRequestDto(7L, "Kazan",
                List.of(new OrderGameRequestDto(1L, 1L), new OrderGameRequestDto(1L, 2L)));
        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(repository, catalog, payments);
    }

    @Test
    void doesNotPersistOrderWhenCatalogIsUnavailable() {
        when(catalog.get(1L)).thenThrow(new ResourceAccessException("timeout"));
        assertThatThrownBy(() -> service.create(new CreateOrderRequestDto(7L, "Kazan",
                List.of(new OrderGameRequestDto(1L, 1L)))))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_GATEWAY);
        verifyNoInteractions(repository);
    }

    @Test
    void successfulPaymentCreatesDurablePendingEvent() {
        var order = order(OrderStatus.PENDING_PAYMENT);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        when(payments.createPayment(any())).thenReturn(payment(PaymentStatus.PAYMENT_SUCCEEDED));
        when(repository.save(order)).thenReturn(order);

        var result = service.processPayment(new OrderPaymentRequest(42L, PaymentMethod.CARD));

        assertThat(result.orderStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaymentId()).isEqualTo(100L);
        assertThat(order.isPaymentEventPublished()).isFalse();
        verify(payments).createPayment(new CreatePaymentRequestDto(42L, PaymentMethod.CARD, new BigDecimal("1999.00")));
    }

    @Test
    void failedPaymentNeverMakesOrderEligibleForPaidEvent() {
        var order = order(OrderStatus.PENDING_PAYMENT);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        when(payments.createPayment(any())).thenReturn(payment(PaymentStatus.PAYMENT_FAILED));
        when(repository.save(order)).thenReturn(order);

        assertThat(service.processPayment(new OrderPaymentRequest(42L, PaymentMethod.CARD)).orderStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);
    }

    @Test
    void repeatedPaymentReturnsExistingResultWithoutChargingAgain() {
        var order = order(OrderStatus.PAID);
        order.setPaymentId(100L);
        order.setPaymentMethod(PaymentMethod.CARD);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));

        assertThat(service.processPayment(new OrderPaymentRequest(42L, PaymentMethod.CARD)).orderStatus())
                .isEqualTo(OrderStatus.PAID);
        verifyNoInteractions(payments);
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsChangingMethodOfExistingPayment() {
        var order = order(OrderStatus.PAID);
        order.setPaymentId(100L);
        order.setPaymentMethod(PaymentMethod.CARD);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        assertThatThrownBy(() -> service.processPayment(new OrderPaymentRequest(42L, PaymentMethod.QR)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.CONFLICT);
        verifyNoInteractions(payments);
    }

    @Test
    void paymentTimeoutLeavesOrderPending() {
        var order = order(OrderStatus.PENDING_PAYMENT);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        when(payments.createPayment(any())).thenThrow(new ResourceAccessException("timeout"));

        assertThatThrownBy(() -> service.processPayment(new OrderPaymentRequest(42L, PaymentMethod.CARD)))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsPaymentResponseForDifferentOrder() {
        var order = order(OrderStatus.PENDING_PAYMENT);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        when(payments.createPayment(any())).thenReturn(new CreatePaymentResponseDto(
                100L, 999L, PaymentMethod.CARD, PaymentStatus.PAYMENT_SUCCEEDED, new BigDecimal("1999.00")));
        assertThatThrownBy(() -> service.processPayment(new OrderPaymentRequest(42L, PaymentMethod.CARD)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_GATEWAY);
        verify(repository, never()).save(any());
    }

    @Test
    void assignsDeliveryToPaidOrder() {
        var order = order(OrderStatus.PAID);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        service.processDeliveryAssigned(new DeliveryAssignedEvent(42L, "courier-1", 25));
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.DELIVERY_ASSIGNED);
        assertThat(order.getCourierName()).isEqualTo("courier-1");
        assertThat(order.getEtaMinutes()).isEqualTo(25);
        verify(repository).save(order);
    }

    @Test
    void deliveryCannotTurnFailedPaymentIntoSuccessfulOrder() {
        var order = order(OrderStatus.PAYMENT_FAILED);
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        assertThatThrownBy(() -> service.processDeliveryAssigned(new DeliveryAssignedEvent(42L, "courier-1", 25)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        verify(repository, never()).save(any());
    }

    @Test
    void repeatedDeliveryEventDoesNotOverwriteAssignment() {
        var order = order(OrderStatus.DELIVERY_ASSIGNED);
        order.setCourierName("original-courier");
        when(repository.findByIdForUpdate(42L)).thenReturn(Optional.of(order));
        service.processDeliveryAssigned(new DeliveryAssignedEvent(42L, "another-courier", 50));
        assertThat(order.getCourierName()).isEqualTo("original-courier");
        verify(repository, never()).save(any());
    }

    @Test
    void missingOrderReturnsNotFound() {
        when(repository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(404L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.NOT_FOUND);
    }

    private OrderEntity order(OrderStatus status) {
        var order = new OrderEntity();
        order.setId(42L);
        order.setAddress("Kazan");
        order.setTotalAmount(new BigDecimal("1999.00"));
        order.setOrderStatus(status);
        return order;
    }

    private CreatePaymentResponseDto payment(PaymentStatus status) {
        return new CreatePaymentResponseDto(100L, 42L, PaymentMethod.CARD, status, new BigDecimal("1999.00"));
    }
}
