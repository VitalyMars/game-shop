package vit.fill.gameservice.api;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import vit.fill.gameservice.domain.Game;
import vit.fill.gameservice.domain.GameService;
import java.util.List;

@RestController
@RequestMapping("/games")
@RequiredArgsConstructor
public class GameController {
    private final GameService service;

    @GetMapping
    public List<Game> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public Game get(@PathVariable Long id) {
        return service.get(id);
    }
}
