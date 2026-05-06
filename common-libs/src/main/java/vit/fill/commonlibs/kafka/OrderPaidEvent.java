package vit.fill.commonlibs.kafka;

import lombok.Builder;
import vit.fill.commonlibs.payment.PaymentMethod;

import java.math.BigDecimal;

@Builder
public record OrderPaidEvent(
        Long orderId,
        String address,
        Long paymentId,
        BigDecimal totalAmount,
        PaymentMethod paymentMethod
) {
}
