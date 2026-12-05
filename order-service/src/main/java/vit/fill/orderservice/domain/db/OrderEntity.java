package vit.fill.orderservice.domain.db;

import jakarta.persistence.*;
import lombok.*;
import vit.fill.commonlibs.order.OrderStatus;
import vit.fill.commonlibs.payment.PaymentMethod;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class OrderEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false, length = 500)
    private String address;

    private String courierName;
    private Integer etaMinutes;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private OrderStatus orderStatus;

    private Long paymentId;

    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;

    // Stored in the same transaction as PAID; the publisher retries until Kafka acknowledges.
    @Column(nullable = false)
    private boolean paymentEventPublished;

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST, orphanRemoval = true)
    @OrderBy("id")
    private Set<OrderGameEntity> games = new LinkedHashSet<>();
}
