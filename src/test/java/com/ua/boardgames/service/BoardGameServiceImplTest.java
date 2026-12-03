package com.ua.boardgames.service;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.exception.BoardGameNotFoundException;
import com.ua.boardgames.repository.BoardGameRepository;
import com.ua.boardgames.service.mapper.BoardGameMapper;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * МОДУЛЬНИЙ (unit) тест сервісу.
 *
 * Сервіс перевіряємо в ізоляції: обидві його залежності, репозиторій і маппер, — моки
 * Mockito. Spring не запускається. Так тест перевіряє лише логіку сервісу (яку гілку обрати,
 * коли кинути 404, що id при створенні скидається), а не роботу сховища чи мапінгу.
 * Маппер перевіряє окремий {@code BoardGameMapperTest}.
 *
 * when(...).thenReturn(...) задає, що поверне мок; verify(...) перевіряє, що виклик відбувся.
 */
class BoardGameServiceImplTest {

    private final BoardGameRepository repository = mock(BoardGameRepository.class);
    private final BoardGameMapper mapper = mock(BoardGameMapper.class);
    private final BoardGameService service = new BoardGameServiceImpl(repository, mapper);

    private BoardGame game(Long id, String title) {
        return new BoardGame(id, title, "Hans im Glück", "Сімейна",
                new BigDecimal("1150.00"), 2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис");
    }

    private BoardGameCardDto card(Long id, String title) {
        return new BoardGameCardDto(id, title, "Hans im Glück", new BigDecimal("1150.00"), "/covers/carcassonne.jpg");
    }

    private BoardGameDetailDto detail(Long id, String title) {
        return new BoardGameDetailDto(id, title, "Hans im Glück", "Сімейна",
                new BigDecimal("1150.00"), 2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис");
    }

    private BoardGameRequest request() {
        return new BoardGameRequest("Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 2, 4, 45, 8, "/covers/azul.jpg", "Опис");
    }

    // --- findAll ---

    @Test
    void findAll_withoutGenre_mapsEveryGameToCard() {
        BoardGame carcassonne = game(1L, "Каркасон");
        BoardGame dixit = game(3L, "Діксіт");
        when(repository.findAll()).thenReturn(List.of(carcassonne, dixit));
        when(mapper.toCard(carcassonne)).thenReturn(card(1L, "Каркасон"));
        when(mapper.toCard(dixit)).thenReturn(card(3L, "Діксіт"));

        List<BoardGameCardDto> cards = service.findAll(null);

        assertThat(cards).extracting(BoardGameCardDto::title).containsExactly("Каркасон", "Діксіт");
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withBlankGenre_returnsAllGames() {
        when(repository.findAll()).thenReturn(List.of());

        assertThat(service.findAll("  ")).isEmpty();

        verify(repository).findAll();
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withGenre_filtersThroughRepository() {
        BoardGame dixit = game(3L, "Діксіт");
        when(repository.findByGenre("Вечірня")).thenReturn(List.of(dixit));
        when(mapper.toCard(dixit)).thenReturn(card(3L, "Діксіт"));

        List<BoardGameCardDto> cards = service.findAll("Вечірня");

        assertThat(cards).extracting(BoardGameCardDto::title).containsExactly("Діксіт");
        verify(repository, never()).findAll();
    }

    // --- findById ---

    @Test
    void findById_existing_returnsDetailFromMapper() {
        BoardGame carcassonne = game(1L, "Каркасон");
        BoardGameDetailDto expected = detail(1L, "Каркасон");
        when(repository.findById(1L)).thenReturn(Optional.of(carcassonne));
        when(mapper.toDetail(carcassonne)).thenReturn(expected);

        assertThat(service.findById(1L)).isSameAs(expected);
    }

    @Test
    void findById_missing_throwsNotFound_andDoesNotMap() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BoardGameNotFoundException.class)
                .hasMessage("Гру з id=999 не знайдено");
        verifyNoInteractions(mapper);
    }

    // --- create ---

    @Test
    void create_resetsIdSavesAndReturnsDetailWithAssignedId() {
        BoardGameRequest request = request();
        BoardGame fromRequest = game(77L, "Азул");          // навіть якщо маппер дасть id…
        BoardGame saved = game(6L, "Азул");
        BoardGameDetailDto expected = detail(6L, "Азул");
        List<Long> idsPassedToSave = new ArrayList<>();
        when(mapper.toDomain(request)).thenReturn(fromRequest);
        when(repository.save(any())).thenAnswer(inv -> {
            idsPassedToSave.add(inv.<BoardGame>getArgument(0).getId());
            return saved;                                   // сховище призначило id=6
        });
        when(mapper.toDetail(saved)).thenReturn(expected);

        BoardGameDetailDto created = service.create(request);

        assertThat(idsPassedToSave).containsExactly((Long) null);   // …сервіс його скидає
        assertThat(created.id()).isEqualTo(6L);
    }

    // --- update ---

    @Test
    void update_existing_savesWithIdFromPath() {
        BoardGameRequest request = request();
        BoardGame fromRequest = game(null, "Азул");
        BoardGameDetailDto expected = detail(1L, "Азул");
        when(repository.findById(1L)).thenReturn(Optional.of(game(1L, "Каркасон")));
        when(mapper.toDomain(request)).thenReturn(fromRequest);
        when(repository.save(fromRequest)).thenReturn(fromRequest);
        when(mapper.toDetail(fromRequest)).thenReturn(expected);

        BoardGameDetailDto updated = service.update(1L, request);

        assertThat(fromRequest.getId()).isEqualTo(1L);      // id взято зі шляху
        assertThat(updated).isSameAs(expected);
        verify(repository).save(fromRequest);
    }

    @Test
    void update_missing_throwsNotFound_andDoesNotSave() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, request()))
                .isInstanceOf(BoardGameNotFoundException.class);
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    // --- delete ---

    @Test
    void delete_existing_removesFromRepository() {
        when(repository.deleteById(2L)).thenReturn(true);

        service.delete(2L);

        verify(repository).deleteById(2L);
    }

    @Test
    void delete_missing_throwsNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(BoardGameNotFoundException.class)
                .hasMessage("Гру з id=999 не знайдено");
    }
}
