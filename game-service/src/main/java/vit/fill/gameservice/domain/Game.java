package vit.fill.gameservice.domain;

public record Game(
        Long id,
        String title,
        Integer price,
        String genre
) {
}
