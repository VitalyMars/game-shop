package vit.fill.deliveryservice.domain;

import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

public interface DeliveryEntityRepository extends JpaRepository<DeliveryEntity, Long> {
    Optional<DeliveryEntity> findByOrderId(Long orderId);
    List<DeliveryEntity> findTop50ByAssignedEventPublishedFalseOrderById();

    @Modifying
    @Query(value = """
            insert into deliveries (order_id, address, courier_name, eta_minutes, assigned_event_published)
            values (:orderId, :address, :courier, :eta, false)
            on conflict (order_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(Long orderId, String address, String courier, Integer eta);

    @Modifying
    @Transactional
    @Query("update DeliveryEntity d set d.assignedEventPublished = true where d.id = :id")
    void markAssignedEventPublished(Long id);
}
