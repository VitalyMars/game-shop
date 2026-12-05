package vit.fill.deliveryservice.kafka;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import vit.fill.deliveryservice.domain.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryAssignedEventPublisherTest {
    @Mock DeliveryEntityRepository repository;
    @Mock KafkaTemplate<Object, Object> template;
    DeliveryAssignedEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new DeliveryAssignedEventPublisher(repository, template);
        ReflectionTestUtils.setField(publisher, "topic", "delivery.events");
        var delivery = new DeliveryEntity();
        delivery.setId(10L);
        delivery.setOrderId(1L);
        delivery.setCourierName("courier-7");
        delivery.setEtaMinutes(20);
        when(repository.findTop50ByAssignedEventPublishedFalseOrderById()).thenReturn(List.of(delivery));
    }

    @Test
    void publishesStoredAssignment() {
        when(template.send(eq("delivery.events"), eq(1L), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        publisher.publishPending();
        var event = ArgumentCaptor.forClass(DeliveryAssignedEvent.class);
        verify(template).send(eq("delivery.events"), eq(1L), event.capture());
        assertThat(event.getValue()).isEqualTo(new DeliveryAssignedEvent(1L, "courier-7", 20));
        verify(repository).markAssignedEventPublished(10L);
    }

    @Test
    void brokerFailureLeavesAssignmentAvailableForRetry() {
        when(template.send(eq("delivery.events"), eq(1L), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")))
                .thenReturn(CompletableFuture.completedFuture(null));
        publisher.publishPending();
        verify(repository, never()).markAssignedEventPublished(any());
        publisher.publishPending();
        verify(repository).markAssignedEventPublished(10L);
    }
}
