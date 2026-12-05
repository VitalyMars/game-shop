package vit.fill.commonlibs.game;

import java.math.BigDecimal;

public record GameDto(Long id, String title, BigDecimal price, String genre) {
}
