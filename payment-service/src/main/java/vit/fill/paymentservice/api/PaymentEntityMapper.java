package vit.fill.paymentservice.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vit.fill.commonlibs.payment.CreatePaymentResponseDto;
import vit.fill.paymentservice.PaymentEntity;

@Mapper(componentModel = "spring")
public interface PaymentEntityMapper {
    @Mapping(source = "id", target = "paymentId")
    CreatePaymentResponseDto toResponseDto(PaymentEntity entity);
}
