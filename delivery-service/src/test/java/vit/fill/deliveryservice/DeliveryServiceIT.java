package vit.fill.deliveryservice;

import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.testcontainers.containers.PostgreSQLContainer;

import org.testcontainers.kafka.KafkaContainer;
import vit.fill.commonlibs.kafka.*;
import vit.fill.commonlibs.payment.PaymentMethod;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;

@Import(DeliveryServiceIT.Containers.class)
@DirtiesContext
@SpringBootTest
class DeliveryServiceIT {

    @Autowired KafkaContainer kafka;

    @Autowired JdbcTemplate jdbc;
    @Autowired KafkaTemplate<Object, Object> template;

    @Test
    void duplicatePaidEventsCreateOneDeliveryAndPublishStoredAssignment() throws Exception {
        var event = new OrderPaidEvent(42L, "Kazan", 100L, new BigDecimal("99.00"), PaymentMethod.CARD);
        try (var consumer = new KafkaConsumer<>(consumerProperties("assigned"),
                new LongDeserializer(), new JsonDeserializer<>(DeliveryAssignedEvent.class, false))) {
            consumer.subscribe(List.of("delivery.events"));
            template.send("order.events", 42L, event).get();
            template.send("order.events", 42L, event).get();
            var received = new ArrayList<DeliveryAssignedEvent>();

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(record -> {
                    if (record.key().equals(42L)) received.add(record.value());
                });
                assertThat(received).isNotEmpty();
                assertThat(jdbc.queryForObject("select count(*) from deliveries where order_id = 42", Long.class))
                        .isEqualTo(1);
            });
            var stored = jdbc.queryForMap("select courier_name, eta_minutes from deliveries where order_id = 42");
            assertThat(received.getFirst().courierName()).isEqualTo(stored.get("courier_name"));
            assertThat(received.getFirst().etaMinutes()).isEqualTo(stored.get("eta_minutes"));
            assertThat(received.getFirst().etaMinutes()).isBetween(10, 44);
        }
    }

    @Test
    void invalidEventGoesToDeadLetterTopicWithoutDelivery() throws Exception {
        try (var consumer = new KafkaConsumer<>(consumerProperties("dlt"),
                new LongDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of("order.events.DLT"));
            template.send("order.events", 999L,
                    new OrderPaidEvent(999L, "", 100L, new BigDecimal("99.00"), PaymentMethod.CARD)).get();
            var received = new ArrayList<String>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(record -> {
                    if (record.key().equals(999L)) received.add(record.value());
                });
                assertThat(received).isNotEmpty();
            });
            assertThat(jdbc.queryForObject("select count(*) from deliveries where order_id = 999", Long.class)).isZero();
        }
    }

    private Properties consumerProperties(String suffix) {
        var props = new Properties();
        props.put("bootstrap.servers", kafka.getBootstrapServers());
        props.put("group.id", "delivery-it-" + suffix + "-" + UUID.randomUUID());
        props.put("auto.offset.reset", "earliest");
        props.put("enable.auto.commit", "false");
        return props;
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
