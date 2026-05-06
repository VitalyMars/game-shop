package vit.fill.gameservice.domain.db;

import vit.fill.gameservice.domain.Game;

public class GameMapper {

    public Game toDomain(
            GameEntity entity
    ){
        return new Game(
                entity.getId(),
                entity.getTitle(),
                entity.getPrice(),
                entity.getGenre()
        );
    }

    public GameEntity toDomain(
            Game game
    ){
        return new GameEntity(
                game.id(),
                game.title(),
                game.price(),
                game.genre()
        );
    }

}
