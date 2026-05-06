package vit.fill.deliveryservice.domain;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
@RequiredArgsConstructor
public class DeliveryService {

    private final DeliveryEntityRepository deliveryEntityRepository;
    private final KafkaTemplate<Long, DeliveryAssignedEvent> kafkaTemplate;

    @Value("${delivery-assigned-topic}")
    private String deliveryAssignedTopic;

    public void processDeliveryAssigned(
            OrderPaidEvent event
    ) {

        var found = deliveryEntityRepository.findByOrderId(event.orderId());

        if (found.isPresent()){
            log.info("Found order delivery was already assigned: {}", found.get());
            return;
        }

        var assignedDelivery = assignDelivery(event);
        sendDeliveryAssigned(assignedDelivery);
    }


    private DeliveryEntity assignDelivery(
            OrderPaidEvent event
    ) {
        var deliveryAssigned = new DeliveryEntity();

        deliveryAssigned.setAddress(event.address());
        deliveryAssigned.setCourierName("courier_id_" + ThreadLocalRandom.current().nextInt(100));
        deliveryAssigned.setOrderId(event.orderId());
        deliveryAssigned.setEtaMinutes(ThreadLocalRandom.current().nextInt(10, 45));

        log.info("saved order delivery was assigned: delivery = {}", deliveryAssigned);

        return deliveryEntityRepository.save(deliveryAssigned);
    }

    private void sendDeliveryAssigned(
            DeliveryEntity assignedDelivery
    ) {
        kafkaTemplate.send(
                deliveryAssignedTopic,
                assignedDelivery.getOrderId(),
                DeliveryAssignedEvent.builder()
                        .orderId(assignedDelivery.getOrderId())
                        .courierName(assignedDelivery.getCourierName())
                        .etaMinutes(assignedDelivery.getEtaMinutes())
                        .build()
        ).thenAccept( result -> {
            log.info("Delivery assigned event sent: id = {}", assignedDelivery.getId());
        });
    }
}
