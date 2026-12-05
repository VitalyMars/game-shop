package vit.fill.deliveryservice.kafka;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import vit.fill.deliveryservice.domain.DeliveryService;

@Component
@RequiredArgsConstructor
public class OrderPaidKafkaConsumer {
    private final DeliveryService service;

    @KafkaListener(topics = "${order-paid-topic}")
    public void listen(OrderPaidEvent event) {
        service.processDeliveryAssigned(event);
    }
}
