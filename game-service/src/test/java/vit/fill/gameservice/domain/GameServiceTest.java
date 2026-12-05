package vit.fill.gameservice.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import vit.fill.gameservice.domain.db.*;
import java.math.BigDecimal;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {
    @Mock GameRepository repository;

    @Test
    void returnsCatalogPriceWithoutLosingCents() {
        when(repository.findById(1L)).thenReturn(Optional.of(
                new GameEntity(1L, "Portal", new BigDecimal("999.99"), "Puzzle")));
        assertThat(new GameService(repository, new GameMapper()).get(1L).price())
                .isEqualByComparingTo("999.99");
    }

    @Test
    void missingGameReturnsNotFound() {
        when(repository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> new GameService(repository, new GameMapper()).get(404L))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
    }
}
