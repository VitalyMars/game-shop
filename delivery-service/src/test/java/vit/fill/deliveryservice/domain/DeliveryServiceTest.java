package vit.fill.deliveryservice.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vit.fill.commonlibs.kafka.OrderPaidEvent;
import vit.fill.commonlibs.payment.PaymentMethod;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {
    @Mock DeliveryEntityRepository repository;

    @Test
    void storesAssignmentWithValidCourierAndEta() {
        new DeliveryService(repository).processDeliveryAssigned(
                new OrderPaidEvent(1L, "Kazan", 5L, new BigDecimal("99.00"), PaymentMethod.CARD));
        verify(repository).insertIfAbsent(eq(1L), eq("Kazan"),
                startsWith("courier_id_"), intThat(eta -> eta >= 10 && eta < 45));
    }

    @Test
    void rejectsMalformedEventWithoutWritingToDatabase() {
        assertThatThrownBy(() -> new DeliveryService(repository).processDeliveryAssigned(
                new OrderPaidEvent(1L, "", 5L, new BigDecimal("99.00"), PaymentMethod.CARD)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }
}
