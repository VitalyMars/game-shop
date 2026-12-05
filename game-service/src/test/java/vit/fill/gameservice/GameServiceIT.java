package vit.fill.gameservice;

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


import vit.fill.gameservice.domain.Game;
import static org.assertj.core.api.Assertions.*;

@Import(GameServiceIT.Containers.class)
@DirtiesContext
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GameServiceIT {


    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;

    @Test
    void migrationCreatesCatalogAndHttpReturnsDatabasePrice() {
        var response = http.getForEntity("/games/1", Game.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().title()).isEqualTo("Portal 2");
        assertThat(response.getBody().price()).isEqualByComparingTo(
                jdbc.queryForObject("select price from games where id = 1", java.math.BigDecimal.class));
        assertThat(http.getForObject("/games", Game[].class)).hasSize(3);
    }

    @Test
    void unknownGameReturnsProblemDetails() {
        var response = http.getForEntity("/games/99999", String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getHeaders().getContentType().toString()).startsWith("application/problem+json");
        assertThat(response.getBody()).contains("Game not found");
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
