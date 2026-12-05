package vit.fill.deliveryservice.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "deliveries")
@Getter
@Setter
@NoArgsConstructor
public class DeliveryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Column(nullable = false)
    private String courierName;

    @Column(nullable = false, length = 500)
    private String address;

    @Column(nullable = false)
    private Integer etaMinutes;

    @Column(nullable = false)
    private boolean assignedEventPublished;
}
