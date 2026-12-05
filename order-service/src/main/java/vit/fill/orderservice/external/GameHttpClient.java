package vit.fill.orderservice.external;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import vit.fill.commonlibs.game.GameDto;

public interface GameHttpClient {
    @GetExchange("/games/{id}")
    GameDto get(@PathVariable Long id);
}
