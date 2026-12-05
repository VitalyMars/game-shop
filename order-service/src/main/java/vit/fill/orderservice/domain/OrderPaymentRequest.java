package vit.fill.orderservice.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import vit.fill.commonlibs.payment.PaymentMethod;

public record OrderPaymentRequest(
        @NotNull @Positive Long orderId,
        @NotNull PaymentMethod paymentMethod
) {
}
