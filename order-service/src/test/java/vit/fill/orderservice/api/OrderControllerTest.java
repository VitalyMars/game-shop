package vit.fill.orderservice.api;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vit.fill.orderservice.domain.OrderProcessor;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderProcessor service;

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"customerId\":1,\"address\":\"Kazan\",\"games\":[]}",
            "{\"customerId\":1,\"address\":\" \",\"games\":[{\"gameId\":1,\"quantity\":1}]}",
            "{\"customerId\":1,\"address\":\"Kazan\",\"games\":[{\"gameId\":1,\"quantity\":0}]}",
            "{\"customerId\":1,\"address\":\"Kazan\",\"games\":[null]}",
            "{\"address\":\"Kazan\",\"games\":[{\"gameId\":1,\"quantity\":1}]}"
    })
    void rejectsInvalidOrderBeforeCallingBusinessLogic(String body) throws Exception {
        mvc.perform(post("/orders").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsMissingPaymentMethod() throws Exception {
        mvc.perform(post("/orders/pay").contentType(APPLICATION_JSON).content("{\"orderId\":1}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
