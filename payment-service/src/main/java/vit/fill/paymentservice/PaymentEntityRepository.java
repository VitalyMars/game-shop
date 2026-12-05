package vit.fill.paymentservice;

import org.springframework.data.jpa.repository.*;
import java.math.BigDecimal;
import java.util.Optional;

public interface PaymentEntityRepository extends JpaRepository<PaymentEntity, Long> {
    Optional<PaymentEntity> findByOrderId(Long orderId);

    // PostgreSQL guarantees one payment per order, including concurrent requests.
    @Modifying
    @Query(value = """
            insert into payments (order_id, total_amount, payment_method, payment_status)
            values (:orderId, :amount, :method, :status)
            on conflict (order_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(Long orderId, BigDecimal amount, String method, String status);
}
