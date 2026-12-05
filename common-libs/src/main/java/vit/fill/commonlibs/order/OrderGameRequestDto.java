package vit.fill.commonlibs.order;

import jakarta.validation.constraints.*;

public record OrderGameRequestDto(
        @NotNull @Positive Long gameId,
        @NotNull @Positive @Max(100) Long quantity
) {
}
