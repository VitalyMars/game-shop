package vit.fill.orderservice;

import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.LongDeserializer;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.testcontainers.containers.PostgreSQLContainer;

import org.testcontainers.kafka.KafkaContainer;
import vit.fill.commonlibs.game.GameDto;
import vit.fill.commonlibs.kafka.*;
import vit.fill.commonlibs.order.*;
import vit.fill.commonlibs.payment.*;
import vit.fill.orderservice.domain.OrderPaymentRequest;
import vit.fill.orderservice.domain.db.*;
import vit.fill.orderservice.external.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Import(OrderServiceIT.Containers.class)
@DirtiesContext
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderServiceIT {

    @Autowired KafkaContainer kafka;

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired KafkaTemplate<Object, Object> template;
    @Autowired OrderEntityRepository orders;
    @Autowired PlatformTransactionManager transactions;
    @MockitoBean GameHttpClient catalog;
    @MockitoBean PaymentHttpClient payments;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from list_of_games");
        jdbc.update("delete from orders");
        when(catalog.get(anyLong())).thenAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            return new GameDto(id, "Game " + id, new BigDecimal("999.90"), "Puzzle");
        });
        when(payments.createPayment(any())).thenAnswer(invocation -> {
            CreatePaymentRequestDto request = invocation.getArgument(0);
            return new CreatePaymentResponseDto(100L, request.orderId(), request.paymentMethod(),
                    request.paymentMethod() == PaymentMethod.CARD
                            ? PaymentStatus.PAYMENT_SUCCEEDED : PaymentStatus.PAYMENT_FAILED,
                    request.totalAmount());
        });
    }

    @Test
    void restOrderPersistsJoinedRowsAndCompletesKafkaRoundTrip() throws Exception {
        var response = http.postForEntity("/orders",
                new CreateOrderRequestDto(7L, "Kazan",
                        List.of(new OrderGameRequestDto(1L, 2L), new OrderGameRequestDto(2L, 1L))),
                OrderDto.class);
        assertThat(response.getStatusCode().value()).isEqualTo(201);
        var order = response.getBody();
        assertThat(response.getHeaders().getLocation().getPath()).isEqualTo("/orders/" + order.id());
        assertThat(order.totalAmount()).isEqualByComparingTo("2999.70");

        var joined = jdbc.queryForList("""
                select o.customer_id, g.game_id, g.quantity, g.price_at_purchase
                from orders o join list_of_games g on g.order_id = o.id
                where o.id = ? order by g.game_id
                """, order.id());
        assertThat(joined).hasSize(2);
        assertThat(joined.getFirst().get("customer_id")).isEqualTo(7L);
        assertThat(joined.getFirst().get("quantity")).isEqualTo(2L);
        assertThat((BigDecimal) joined.getFirst().get("price_at_purchase")).isEqualByComparingTo("999.90");
        assertThat(jdbc.queryForObject("""
                select sum(g.quantity * g.price_at_purchase)
                from orders o join list_of_games g on g.order_id = o.id where o.id = ?
                """, BigDecimal.class, order.id())).isEqualByComparingTo(order.totalAmount());

        try (var consumer = paidEvents()) {
            consumer.subscribe(List.of("order.events"));
            var paid = http.postForObject("/orders/pay",
                    new OrderPaymentRequest(order.id(), PaymentMethod.CARD), OrderDto.class);
            assertThat(paid.orderStatus()).isEqualTo(OrderStatus.PAID);

            var received = new ArrayList<OrderPaidEvent>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(record -> {
                    if (record.key().equals(order.id())) received.add(record.value());
                });
                assertThat(received).isNotEmpty();
            });
            assertThat(received.getFirst().totalAmount()).isEqualByComparingTo("2999.70");
            template.send("delivery.events", order.id(),
                    new DeliveryAssignedEvent(order.id(), "test-courier", 20)).get();

            await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                    assertThat(jdbc.queryForObject("select status from orders where id = ?", String.class, order.id()))
                            .isEqualTo("DELIVERY_ASSIGNED"));
            var delivered = http.getForObject("/orders/" + order.id(), OrderDto.class);
            assertThat(delivered.courierName()).isEqualTo("test-courier");
            assertThat(delivered.games()).hasSize(2);
        }
    }

    @Test
    void repeatedPaymentDoesNotInvokeProviderAgain() {
        var order = createOrder();
        var request = new OrderPaymentRequest(order.id(), PaymentMethod.CARD);
        var first = http.postForObject("/orders/pay", request, OrderDto.class);
        var second = http.postForObject("/orders/pay", request, OrderDto.class);
        assertThat(first.orderStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(second.orderStatus()).isEqualTo(OrderStatus.PAID);
        verify(payments, times(1)).createPayment(any());
    }

    @Test
    void declinedPaymentIsExcludedFromPendingEvents() {
        var order = createOrder();
        var failed = http.postForObject("/orders/pay",
                new OrderPaymentRequest(order.id(), PaymentMethod.QR), OrderDto.class);
        assertThat(failed.orderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(orders.findTop50ByOrderStatusAndPaymentEventPublishedFalseOrderById(OrderStatus.PAID)).isEmpty();
    }

    @Test
    void catalogFailureReturns502WithoutPartialOrder() {
        when(catalog.get(1L)).thenThrow(new ResourceAccessException("timeout"));
        var result = http.postForEntity("/orders",
                new CreateOrderRequestDto(7L, "Kazan", List.of(new OrderGameRequestDto(1L, 1L))), String.class);
        assertThat(result.getStatusCode().value()).isEqualTo(502);
        assertThat(jdbc.queryForObject("select count(*) from orders", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from list_of_games", Long.class)).isZero();
    }

    @Test
    void databaseConstraintFailureRollsBackOrderAndAllLines() {
        var order = new OrderEntity();
        order.setCustomerId(7L);
        order.setAddress("Kazan");
        order.setOrderStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotalAmount(BigDecimal.ONE);
        var line = new OrderGameEntity();
        line.setOrder(order);
        line.setGameId(1L);
        line.setQuantity(0L); // Deliberately bypass REST validation to exercise the DB constraint.
        line.setPriceAtPurchase(BigDecimal.ONE);
        order.getGames().add(line);

        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(
                status -> orders.saveAndFlush(order))).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("select count(*) from orders", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from list_of_games", Long.class)).isZero();
    }

    private OrderDto createOrder() {
        return http.postForObject("/orders",
                new CreateOrderRequestDto(7L, "Kazan", List.of(new OrderGameRequestDto(1L, 1L))), OrderDto.class);
    }

    private KafkaConsumer<Long, OrderPaidEvent> paidEvents() {
        var props = new Properties();
        props.put("bootstrap.servers", kafka.getBootstrapServers());
        props.put("group.id", "order-it-" + UUID.randomUUID());
        props.put("auto.offset.reset", "earliest");
        props.put("enable.auto.commit", "false");
        return new KafkaConsumer<>(props, new LongDeserializer(), new JsonDeserializer<>(OrderPaidEvent.class, false));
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
        @Bean
        @ServiceConnection
        KafkaContainer kafka() {
            return new KafkaContainer("apache/kafka-native:3.8.0");
        }
    }
}
