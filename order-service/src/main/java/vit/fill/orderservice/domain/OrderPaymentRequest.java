package vit.fill.orderservice.domain;

import vit.fill.commonlibs.payment.PaymentMethod;

public record OrderPaymentRequest(
        Long orderId,
        PaymentMethod paymentMethod
) {
}
