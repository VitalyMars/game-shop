package vit.fill.paymentservice.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import vit.fill.commonlibs.payment.CreatePaymentRequestDto;
import vit.fill.paymentservice.PaymentEntity;

@Mapper(
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        componentModel = MappingConstants.ComponentModel.SPRING
)
public interface PaymentEntityMapper {

    PaymentEntity toEntity(CreatePaymentRequestDto requestDto);

    @Mapping(source = "id", target = "paymentId")
    vit.fill.commonlibs.payment.CreatePaymentResponseDto toResponseDto(PaymentEntity entity);

}
