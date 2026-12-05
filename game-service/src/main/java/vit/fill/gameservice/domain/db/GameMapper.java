package vit.fill.gameservice.domain.db;

import org.springframework.stereotype.Component;
import vit.fill.gameservice.domain.Game;

@Component
public class GameMapper {
    public Game toDomain(GameEntity entity) {
        return new Game(entity.getId(), entity.getTitle(), entity.getPrice(), entity.getGenre());
    }
}
