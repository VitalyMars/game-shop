package vit.fill.paymentservice.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import vit.fill.commonlibs.payment.CreatePaymentRequestDto;
import vit.fill.commonlibs.payment.CreatePaymentResponseDto;
import vit.fill.paymentservice.domain.PaymentService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService service;

    @PostMapping
    public CreatePaymentResponseDto createPayment(@Valid @RequestBody CreatePaymentRequestDto request) {
        return service.createPay(request);
    }
}
