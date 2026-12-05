package vit.fill.orderservice.external;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import vit.fill.commonlibs.payment.*;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class HttpClientsTest {
    @Test
    void sendsPaymentContractAndParsesResponse() {
        var builder = RestClient.builder().baseUrl("http://payments.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(builder.build()))
                .build().createClient(PaymentHttpClient.class);
        server.expect(requestTo("http://payments.test/api/payments"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"orderId":42,"paymentMethod":"CARD","totalAmount":99.90}
                        """))
                .andRespond(withSuccess("""
                        {"paymentId":7,"orderId":42,"paymentMethod":"CARD",
                         "paymentStatus":"PAYMENT_SUCCEEDED","totalAmount":99.90}
                        """, MediaType.APPLICATION_JSON));

        var response = client.createPayment(new CreatePaymentRequestDto(42L, PaymentMethod.CARD, new BigDecimal("99.90")));
        assertThat(response.paymentId()).isEqualTo(7L);
        assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.PAYMENT_SUCCEEDED);
        server.verify();
    }

    @Test
    void fetchesCatalogItemById() {
        var builder = RestClient.builder().baseUrl("http://catalog.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(builder.build()))
                .build().createClient(GameHttpClient.class);
        server.expect(requestTo("http://catalog.test/games/3"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":3,"title":"Hades","price":1999.00,"genre":"Roguelike"}
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.get(3L).price()).isEqualByComparingTo("1999.00");
        server.verify();
    }
}
