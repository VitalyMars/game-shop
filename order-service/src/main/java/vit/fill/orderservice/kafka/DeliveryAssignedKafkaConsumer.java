package vit.fill.orderservice.kafka;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import vit.fill.orderservice.domain.OrderProcessor;

@Component
@RequiredArgsConstructor
public class DeliveryAssignedKafkaConsumer {
    private final OrderProcessor orderProcessor;

    @KafkaListener(topics = "${delivery-assigned-topic}")
    public void listen(DeliveryAssignedEvent event) {
        orderProcessor.processDeliveryAssigned(event);
    }
}
