package vit.fill.orderservice.external;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class PaymentHttpClientConfig {
    @Bean
    PaymentHttpClient paymentHttpClient(RestClient.Builder builder,
            @Value("${payment-service.base-url}") String url) {
        return client(builder, url, PaymentHttpClient.class);
    }

    @Bean
    GameHttpClient gameHttpClient(RestClient.Builder builder,
            @Value("${game-service.base-url}") String url) {
        return client(builder, url, GameHttpClient.class);
    }

    private <T> T client(RestClient.Builder builder, String url, Class<T> type) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(5));
        var restClient = builder.clone().baseUrl(url).requestFactory(factory).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build().createClient(type);
    }
}
