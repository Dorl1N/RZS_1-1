package com.ua.boardgames.web;

import com.ua.boardgames.service.BoardGameService;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import com.ua.boardgames.web.dto.GenreCountDto;
import com.ua.boardgames.web.dto.PageDto;
import com.ua.boardgames.web.dto.QuickGameDto;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST API каталогу настільних ігор — повний CRUD.
 *
 *   GET    /api/games?genre=…  → перелік карток (фільтр за жанром — необов'язковий)
 *   GET    /api/games/page     → сторінка карток (?page=&size=&sort=, фільтри ?genre=&players=)
 *   GET    /api/games/search   → повнотекстовий пошук ?q=слова (tsvector + ts_rank)
 *   GET    /api/games/quick    → ігри до 30 хв (SQL-view quick_games)
 *   GET    /api/games/count    → кількість ігор жанру (збережена функція), ?genre=…
 *   GET    /api/games/{id}     → одна гра з деталями (404, якщо немає)
 *   POST   /api/games          → створити гру (201)
 *   PUT    /api/games/{id}     → оновити гру (200 / 404)
 *   DELETE /api/games/{id}     → видалити гру (204 / 404)
 */
@RestController
@RequestMapping("/api/games")
public class BoardGameController {

    private final BoardGameService boardGameService;

    public BoardGameController(BoardGameService boardGameService) {
        this.boardGameService = boardGameService;
    }

    @GetMapping
    public List<BoardGameCardDto> list(@RequestParam(required = false) String genre) {
        return boardGameService.findAll(genre);
    }

    /**
     * Пагінований і сортований перелік. Spring сам збирає {@link Pageable} з параметрів:
     *   ?page=  номер сторінки з 0
     *   ?size=  розмір сторінки
     *   ?sort=  поле[,asc|desc]; можна кілька: ?sort=genre&sort=price,desc
     * Без параметрів діє {@code @PageableDefault}: page=0, size=10, сортування за id
     * (без ORDER BY порядок рядків у PostgreSQL не гарантований, і сторінки «пливли б»).
     * Додаткові фільтри (опційні): ?genre= (без урахування регістру), ?players=.
     */
    @GetMapping("/page")
    public PageDto<BoardGameCardDto> page(@RequestParam(required = false) String genre,
                                          @RequestParam(required = false) Integer players,
                                          @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return boardGameService.findPage(genre, players, pageable);
    }

    /**
     * Повнотекстовий пошук: ?q=слова. Шукає цілі слова в назві, жанрі й описі; якщо слів
     * кілька, гра має містити всі. Найрелевантніші першими (ts_rank).
     * Сталий шлях /search оголошено перед /{id}; Spring і так віддає перевагу сталому
     * сегменту, але так читачеві коду одразу видно, що "search" не сприймається як id.
     */
    @GetMapping("/search")
    public List<BoardGameCardDto> search(@RequestParam String q) {
        return boardGameService.search(q);
    }

    /** Ігри до 30 хвилин — читання SQL-view quick_games. */
    @GetMapping("/quick")
    public List<QuickGameDto> quick() {
        return boardGameService.findQuickGames();
    }

    /** Кількість ігор жанру — виклик збереженої функції count_games_by_genre. */
    @GetMapping("/count")
    public GenreCountDto countByGenre(@RequestParam String genre) {
        return boardGameService.countByGenre(genre);
    }

    @GetMapping("/{id}")
    public BoardGameDetailDto getOne(@PathVariable Long id) {
        return boardGameService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BoardGameDetailDto create(@RequestBody BoardGameRequest request) {
        return boardGameService.create(request);
    }

    @PutMapping("/{id}")
    public BoardGameDetailDto update(@PathVariable Long id, @RequestBody BoardGameRequest request) {
        return boardGameService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        boardGameService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
