package vit.fill.gameservice.domain;

import java.math.BigDecimal;

public record Game(Long id, String title, BigDecimal price, String genre) {
}
