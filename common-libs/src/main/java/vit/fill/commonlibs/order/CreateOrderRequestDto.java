package vit.fill.commonlibs.order;

import java.util.Set;

public record CreateOrderRequestDto(
        Long customerId,
        String address,
        Set<OrderGameRequestDto> games
) {
}
