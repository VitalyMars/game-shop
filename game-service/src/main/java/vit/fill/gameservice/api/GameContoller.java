package vit.fill.gameservice.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vit.fill.gameservice.domain.Game;
import vit.fill.gameservice.domain.GameService;
import vit.fill.gameservice.domain.db.GameRepository;

import java.util.List;

@RestController
@RequestMapping("/games")
@RequiredArgsConstructor
public class GameContoller {

    private final GameService service;


    @GetMapping
    public ResponseEntity<List<Game>> getAll() {
        return ResponseEntity.ok(service.findAll());
    }
}
