package vit.fill.commonlibs.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record CreateOrderRequestDto(
        @NotNull @Positive Long customerId,
        @NotBlank @Size(max = 500) String address,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid OrderGameRequestDto> games
) {
}
