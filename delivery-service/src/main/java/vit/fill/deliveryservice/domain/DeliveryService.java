package vit.fill.deliveryservice.domain;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class DeliveryService {
    private final DeliveryEntityRepository repository;

    @Transactional
    public void processDeliveryAssigned(OrderPaidEvent event) {
        if (event.orderId() == null || event.orderId() <= 0 || event.paymentId() == null
                || event.paymentId() <= 0 || event.address() == null || event.address().isBlank()
                || event.totalAmount() == null || event.totalAmount().signum() <= 0
                || event.paymentMethod() == null) {
            throw new IllegalArgumentException("Invalid paid order event");
        }
        // Replayed or concurrent messages do not overwrite the original courier.
        repository.insertIfAbsent(event.orderId(), event.address(),
                "courier_id_" + ThreadLocalRandom.current().nextInt(100),
                ThreadLocalRandom.current().nextInt(10, 45));
    }
}
