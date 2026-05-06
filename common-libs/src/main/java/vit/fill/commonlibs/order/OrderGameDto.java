package vit.fill.commonlibs.order;

import java.math.BigDecimal;

public record OrderGameDto(

    Long id,
    Long gameId,
    Long quantity,
    BigDecimal priceAtPurchase
) {
}