package vit.fill.gameservice.domain;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import vit.fill.gameservice.domain.db.GameMapper;
import vit.fill.gameservice.domain.db.GameRepository;

import java.util.List;

@Service
@AllArgsConstructor
public class GameService {

    private final GameRepository repository;
    private final GameMapper mapper;

    public List<Game> findAll() {
        return repository.findAll()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }
}
