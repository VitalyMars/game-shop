package vit.fill.orderservice.kafka;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.KafkaListener;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import vit.fill.orderservice.domain.OrderProcessor;

@Slf4j
@AllArgsConstructor
@EnableKafka
public class DeliveryAssignedKafkaConsumer {

    private final OrderProcessor orderProcessors;

    @KafkaListener(
            topics = "${delivery-assigned-topic}",
            containerFactory = "deliveryAssignedEventEventListenerFactory"
    )
    public void listen(DeliveryAssignedEvent event) {
        log.info("Received delivery assigned event: {}", event);

        orderProcessors.processDeliveryAssigned(event);
    }
}
