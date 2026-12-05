package vit.fill.orderservice.kafka;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import vit.fill.commonlibs.order.OrderStatus;
import vit.fill.commonlibs.payment.PaymentMethod;
import vit.fill.orderservice.domain.db.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderPaidEventPublisherTest {
    @Mock OrderEntityRepository repository;
    @Mock KafkaTemplate<Object, Object> template;
    OrderPaidEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new OrderPaidEventPublisher(repository, template);
        ReflectionTestUtils.setField(publisher, "topic", "order.events");
        var order = new OrderEntity();
        order.setId(1L);
        order.setAddress("Kazan");
        order.setPaymentId(10L);
        order.setPaymentMethod(PaymentMethod.CARD);
        order.setTotalAmount(new BigDecimal("99.00"));
        when(repository.findTop50ByOrderStatusAndPaymentEventPublishedFalseOrderById(OrderStatus.PAID))
                .thenReturn(List.of(order));
    }

    @Test
    void marksPublishedOnlyAfterBrokerAcknowledgement() {
        var acknowledgement = new CompletableFuture<SendResult<Object, Object>>();
        acknowledgement.complete(null);
        when(template.send(eq("order.events"), eq(1L), any())).thenReturn(acknowledgement);
        publisher.publishPending();
        var inOrder = inOrder(template, repository);
        var event = ArgumentCaptor.forClass(OrderPaidEvent.class);
        inOrder.verify(template).send(eq("order.events"), eq(1L), event.capture());
        inOrder.verify(repository).markPaymentEventPublished(1L);
        assertThat(event.getValue().paymentId()).isEqualTo(10L);
        assertThat(event.getValue().totalAmount()).isEqualByComparingTo("99.00");
    }

    @Test
    void retriesPendingEventAfterBrokerFailure() {
        when(template.send(eq("order.events"), eq(1L), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")))
                .thenReturn(CompletableFuture.completedFuture(null));

        publisher.publishPending();
        verify(repository, never()).markPaymentEventPublished(any());
        publisher.publishPending();
        verify(repository).markPaymentEventPublished(1L);
        verify(template, times(2)).send(eq("order.events"), eq(1L), any());
    }
}
