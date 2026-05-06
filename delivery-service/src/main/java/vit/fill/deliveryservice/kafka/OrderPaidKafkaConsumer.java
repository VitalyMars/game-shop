package vit.fill.deliveryservice.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.KafkaListener;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import vit.fill.deliveryservice.domain.DeliveryEntityRepository;
import vit.fill.deliveryservice.domain.DeliveryService;

@EnableKafka
@Configuration
@Slf4j
@RequiredArgsConstructor
public class OrderPaidKafkaConsumer {

    private final DeliveryEntityRepository deliveryEntityRepository;
    private final DeliveryService service;

    @KafkaListener(
            topics = "${order-paid-topic}",
            containerFactory = "orderPaidEventListenerFactory"
    )
    public void listen(OrderPaidEvent event){
        log.info("Received order paid event: {}", event);

        service.processDeliveryAssigned(event);
    }
}
