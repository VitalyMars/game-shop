package vit.fill.paymentservice.domain;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vit.fill.paymentservice.PaymentEntityRepository;
import vit.fill.commonlibs.payment.PaymentMethod;
import vit.fill.commonlibs.payment.PaymentStatus;
import vit.fill.commonlibs.payment.CreatePaymentRequestDto;
import vit.fill.commonlibs.payment.CreatePaymentResponseDto;
import vit.fill.paymentservice.api.PaymentEntityMapper;

@Slf4j
@Service
@AllArgsConstructor
public class PaymentService {

    private final PaymentEntityRepository repository;
    private final PaymentEntityMapper mapper;

    public CreatePaymentResponseDto createPay(
            CreatePaymentRequestDto requestDto
    ) {
        var found = repository.findByOrderId(requestDto.orderId());

        if (found.isPresent()){
            log.info("This payment already exist");
            return mapper.toResponseDto(found.get());
        }

        var status = requestDto.paymentMethod().equals(PaymentMethod.QR)
                ? PaymentStatus.PAYMENT_FAILED
                : PaymentStatus.PAYMENT_SUCCEDED;

        var entity = mapper.toEntity(requestDto);
        entity.setPaymentStatus(status);
        var savedEntity = repository.save(entity);
        return mapper.toResponseDto(savedEntity);
    }
}
