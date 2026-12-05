package vit.fill.paymentservice.api;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vit.fill.paymentservice.domain.PaymentService;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean PaymentService service;

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"orderId\":1,\"paymentMethod\":\"CARD\",\"totalAmount\":0}",
            "{\"orderId\":1,\"paymentMethod\":\"CARD\",\"totalAmount\":99.999}",
            "{\"orderId\":1,\"totalAmount\":99}",
            "{\"orderId\":-1,\"paymentMethod\":\"CARD\",\"totalAmount\":99}",
            "{\"orderId\":1,\"paymentMethod\":\"CASH\",\"totalAmount\":99}"
    })
    void rejectsInvalidPayment(String body) throws Exception {
        mvc.perform(post("/api/payments").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
