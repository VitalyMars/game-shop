package vit.fill.paymentservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

import vit.fill.commonlibs.payment.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@Import(PaymentServiceIT.Containers.class)
@DirtiesContext
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PaymentServiceIT {


    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clearPayments() {
        jdbc.update("delete from payments");
    }

    @Test
    void concurrentRequestsCreateExactlyOnePayment() throws Exception {
        var request = new CreatePaymentRequestDto(42L, PaymentMethod.CARD, new BigDecimal("1999.00"));
        try (var executor = Executors.newFixedThreadPool(4)) {
            var results = new ArrayList<Future<CreatePaymentResponseDto>>();
            var start = new CountDownLatch(1);
            for (int i = 0; i < 8; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    var response = http.postForEntity("/api/payments", request, CreatePaymentResponseDto.class);
                    assertThat(response.getStatusCode().value()).isEqualTo(200);
                    return response.getBody();
                }));
            }
            start.countDown();
            var paymentId = results.getFirst().get(20, TimeUnit.SECONDS).paymentId();
            for (var result : results) {
                var response = result.get(20, TimeUnit.SECONDS);
                assertThat(response.paymentId()).isEqualTo(paymentId);
                assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.PAYMENT_SUCCEEDED);
            }
        }
        assertThat(jdbc.queryForObject("select count(*) from payments where order_id = 42", Long.class)).isEqualTo(1);
    }

    @Test
    void conflictingRetryReturns409AndKeepsOriginalAmount() {
        http.postForEntity("/api/payments",
                new CreatePaymentRequestDto(7L, PaymentMethod.CARD, new BigDecimal("100.00")), CreatePaymentResponseDto.class);
        var conflict = http.postForEntity("/api/payments",
                new CreatePaymentRequestDto(7L, PaymentMethod.CARD, new BigDecimal("200.00")), String.class);
        assertThat(conflict.getStatusCode().value()).isEqualTo(409);
        assertThat(jdbc.queryForObject("select total_amount from payments where order_id = 7", BigDecimal.class))
                .isEqualByComparingTo("100.00");
    }

    @Test
    void qrDeclineIsPersisted() {
        var result = http.postForObject("/api/payments",
                new CreatePaymentRequestDto(8L, PaymentMethod.QR, new BigDecimal("100.00")), CreatePaymentResponseDto.class);
        assertThat(result.paymentStatus()).isEqualTo(PaymentStatus.PAYMENT_FAILED);
        assertThat(jdbc.queryForObject("select payment_status from payments where order_id = 8", String.class))
                .isEqualTo("PAYMENT_FAILED");
    }

    @Test
    void invalidRequestDoesNotCreatePayment() {
        var result = http.postForEntity("/api/payments",
                new CreatePaymentRequestDto(9L, PaymentMethod.CARD, BigDecimal.ZERO), String.class);
        assertThat(result.getStatusCode().value()).isEqualTo(400);
        assertThat(jdbc.queryForObject("select count(*) from payments", Long.class)).isZero();
    }
    @Test
    void exposesOpenApiSpecification() {
        var response = http.getForEntity("/v3/api-docs", String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"openapi\"", "\"paths\"");
    }
    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {
        @Bean
        @ServiceConnection
        PostgreSQLContainer<?> postgres() {
            return new PostgreSQLContainer<>("postgres:16");
        }
    }
}
