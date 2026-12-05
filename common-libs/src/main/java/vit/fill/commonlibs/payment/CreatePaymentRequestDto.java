package vit.fill.commonlibs.payment;

import jakarta.validation.constraints.*;
import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record CreatePaymentRequestDto(
        @NotNull @Positive Long orderId,
        @NotNull PaymentMethod paymentMethod,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal totalAmount
) {
}
