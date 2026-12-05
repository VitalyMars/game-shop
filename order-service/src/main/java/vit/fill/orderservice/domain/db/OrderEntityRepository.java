package vit.fill.orderservice.domain.db;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;
import vit.fill.commonlibs.order.OrderStatus;
import java.util.List;
import java.util.Optional;

public interface OrderEntityRepository extends JpaRepository<OrderEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.id = :id")
    Optional<OrderEntity> findByIdForUpdate(Long id);

    List<OrderEntity> findTop50ByOrderStatusAndPaymentEventPublishedFalseOrderById(OrderStatus status);

    @Modifying
    @Transactional
    @Query("update OrderEntity o set o.paymentEventPublished = true where o.id = :id")
    void markPaymentEventPublished(Long id);
}
