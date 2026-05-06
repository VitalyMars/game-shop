package vit.fill.paymentservice.api;


import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vit.fill.commonlibs.payment.CreatePaymentRequestDto;
import vit.fill.paymentservice.domain.PaymentService;

@Slf4j
@RestController
@AllArgsConstructor
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService service;

    @PostMapping
    public vit.fill.commonlibs.payment.CreatePaymentResponseDto createPayment(
            @RequestBody CreatePaymentRequestDto requestDto
    ){
        log.info("Received request : paymentRequest = {}", requestDto);

        return service.createPay(requestDto);
    }

}
