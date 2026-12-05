package vit.fill.orderservice.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import vit.fill.commonlibs.order.OrderStatus;
import vit.fill.orderservice.domain.db.OrderEntityRepository;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class OrderPaidEventPublisher {
    private final OrderEntityRepository repository;
    private final KafkaTemplate<Object, Object> template;
    @Value("${order-paid-topic}")
    private String topic;

    @Scheduled(fixedDelayString = "${app.events.publish-delay-ms:1000}")
    public void publishPending() {
        for (var order : repository.findTop50ByOrderStatusAndPaymentEventPublishedFalseOrderById(OrderStatus.PAID)) {
            try {
                template.send(topic, order.getId(), new OrderPaidEvent(order.getId(), order.getAddress(),
                        order.getPaymentId(), order.getTotalAmount(), order.getPaymentMethod()))
                        .get(15, TimeUnit.SECONDS);
                repository.markPaymentEventPublished(order.getId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("Payment event for order {} remains pending", order.getId(), ex);
                return; // Back off until the next scheduled attempt when Kafka or the DB is unavailable.
            }
        }
    }
}
