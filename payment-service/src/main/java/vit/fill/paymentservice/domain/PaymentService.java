package vit.fill.paymentservice.domain;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vit.fill.paymentservice.PaymentEntityRepository;
import vit.fill.commonlibs.payment.*;
import vit.fill.paymentservice.api.PaymentEntityMapper;

@Service
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentEntityRepository repository;
    private final PaymentEntityMapper mapper;

    @Transactional
    public CreatePaymentResponseDto createPay(CreatePaymentRequestDto request) {
        // Demo payment provider: CARD succeeds, QR is declined. No real money is charged.
        var status = request.paymentMethod() == PaymentMethod.QR
                ? PaymentStatus.PAYMENT_FAILED : PaymentStatus.PAYMENT_SUCCEEDED;
        repository.insertIfAbsent(request.orderId(), request.totalAmount(),
                request.paymentMethod().name(), status.name());
        var payment = repository.findByOrderId(request.orderId()).orElseThrow();
        if (payment.getPaymentMethod() != request.paymentMethod()
                || payment.getTotalAmount().compareTo(request.totalAmount()) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Payment already exists with different amount or method");
        }
        return mapper.toResponseDto(payment);
    }
}
