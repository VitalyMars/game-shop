package vit.fill.orderservice.external;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import vit.fill.commonlibs.payment.CreatePaymentResponseDto;
import vit.fill.commonlibs.payment.CreatePaymentRequestDto;

@HttpExchange(
        accept = "application/json",
        contentType = "application/json",
        url = "/api/payments"
)
public interface PaymentHttpClient {
    @PostExchange
    CreatePaymentResponseDto createPayment(@RequestBody CreatePaymentRequestDto requestDto);
}
