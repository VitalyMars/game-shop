package vit.fill.commonlibs.payment;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record CreatePaymentResponseDto(
        Long paymentId,
        Long orderId,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount
) {
}
