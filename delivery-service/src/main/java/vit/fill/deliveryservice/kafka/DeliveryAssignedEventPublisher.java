package vit.fill.deliveryservice.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vit.fill.commonlibs.kafka.DeliveryAssignedEvent;
import vit.fill.deliveryservice.domain.DeliveryEntityRepository;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class DeliveryAssignedEventPublisher {
    private final DeliveryEntityRepository repository;
    private final KafkaTemplate<Object, Object> template;
    @Value("${delivery-assigned-topic}")
    private String topic;

    @Scheduled(fixedDelayString = "${app.events.publish-delay-ms:1000}")
    public void publishPending() {
        for (var delivery : repository.findTop50ByAssignedEventPublishedFalseOrderById()) {
            try {
                template.send(topic, delivery.getOrderId(), new DeliveryAssignedEvent(delivery.getOrderId(),
                        delivery.getCourierName(), delivery.getEtaMinutes())).get(15, TimeUnit.SECONDS);
                repository.markAssignedEventPublished(delivery.getId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("Assignment event for order {} remains pending", delivery.getOrderId(), ex);
                return;
            }
        }
    }
}
