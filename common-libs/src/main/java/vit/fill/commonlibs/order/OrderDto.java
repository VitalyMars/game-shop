package vit.fill.commonlibs.order;

import java.math.BigDecimal;
import java.util.Set;

public record OrderDto(
    Long id,
    String address,
    String courierName,
    Integer etaMinutes,
    BigDecimal totalAmount,
    OrderStatus orderStatus,
    Set<OrderGameDto> games
) {
}