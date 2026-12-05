package vit.fill.paymentservice.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import vit.fill.commonlibs.payment.*;
import vit.fill.paymentservice.*;
import vit.fill.paymentservice.api.PaymentEntityMapperImpl;
import java.math.BigDecimal;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock PaymentEntityRepository repository;

    @Test
    void cardSucceeds() {
        var entity = payment(PaymentMethod.CARD, PaymentStatus.PAYMENT_SUCCEEDED);
        when(repository.findByOrderId(1L)).thenReturn(Optional.of(entity));
        var result = service().createPay(new CreatePaymentRequestDto(1L, PaymentMethod.CARD, new BigDecimal("99.00")));
        assertThat(result.paymentStatus()).isEqualTo(PaymentStatus.PAYMENT_SUCCEEDED);
        assertThat(result.paymentId()).isEqualTo(10L);
        verify(repository).insertIfAbsent(1L, new BigDecimal("99.00"), "CARD", "PAYMENT_SUCCEEDED");
    }

    @Test
    void qrIsDeclinedByDemoProvider() {
        when(repository.findByOrderId(1L)).thenReturn(Optional.of(payment(PaymentMethod.QR, PaymentStatus.PAYMENT_FAILED)));
        var result = service().createPay(new CreatePaymentRequestDto(1L, PaymentMethod.QR, new BigDecimal("99.00")));
        assertThat(result.paymentStatus()).isEqualTo(PaymentStatus.PAYMENT_FAILED);
        verify(repository).insertIfAbsent(1L, new BigDecimal("99.00"), "QR", "PAYMENT_FAILED");
    }

    @Test
    void reusesPaymentAndAcceptsEquivalentDecimalScale() {
        when(repository.findByOrderId(1L)).thenReturn(Optional.of(payment(PaymentMethod.CARD, PaymentStatus.PAYMENT_SUCCEEDED)));
        var result = service().createPay(new CreatePaymentRequestDto(1L, PaymentMethod.CARD, new BigDecimal("99")));
        assertThat(result.paymentId()).isEqualTo(10L);
    }

    @Test
    void rejectsConflictingAmount() {
        when(repository.findByOrderId(1L)).thenReturn(Optional.of(payment(PaymentMethod.CARD, PaymentStatus.PAYMENT_SUCCEEDED)));
        assertThatThrownBy(() -> service().createPay(
                new CreatePaymentRequestDto(1L, PaymentMethod.CARD, new BigDecimal("100"))))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");
    }

    private PaymentService service() {
        return new PaymentService(repository, new PaymentEntityMapperImpl());
    }

    private PaymentEntity payment(PaymentMethod method, PaymentStatus status) {
        var payment = new PaymentEntity();
        payment.setId(10L);
        payment.setOrderId(1L);
        payment.setTotalAmount(new BigDecimal("99.00"));
        payment.setPaymentMethod(method);
        payment.setPaymentStatus(status);
        return payment;
    }
}
