package com.ua.boardgames.service.mapper;

import com.ua.boardgames.domain.BoardGame;
import com.ua.boardgames.web.dto.BoardGameCardDto;
import com.ua.boardgames.web.dto.BoardGameDetailDto;
import com.ua.boardgames.web.dto.BoardGameRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** UNIT-тест маппера: domain → DTO та вхідний DTO → domain. */
class BoardGameMapperTest {

    private final BoardGameMapper mapper = new BoardGameMapper();

    private BoardGame sample() {
        return new BoardGame(1L, "Каркасон", "Hans im Glück", "Сімейна",
                new BigDecimal("1150.00"), 2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис");
    }

    @Test
    void toCard_takesOnlyCardFields() {
        BoardGameCardDto card = mapper.toCard(sample());

        assertThat(card).isEqualTo(new BoardGameCardDto(1L, "Каркасон", "Hans im Glück",
                new BigDecimal("1150.00"), "/covers/carcassonne.jpg"));
    }

    @Test
    void toDetail_copiesAllFields() {
        BoardGameDetailDto detail = mapper.toDetail(sample());

        assertThat(detail).isEqualTo(new BoardGameDetailDto(1L, "Каркасон", "Hans im Glück", "Сімейна",
                new BigDecimal("1150.00"), 2, 5, 35, 7, "/covers/carcassonne.jpg", "Опис"));
    }

    @Test
    void toDomain_copiesFieldsAndLeavesIdEmpty() {
        BoardGameRequest request = new BoardGameRequest("Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 2, 4, 45, 8, "/covers/azul.jpg", "Опис");

        BoardGame game = mapper.toDomain(request);

        assertThat(game.getId()).isNull();
        assertThat(game.getTitle()).isEqualTo("Азул");
        assertThat(game.getPublisher()).isEqualTo("Plan B Games");
        assertThat(game.getGenre()).isEqualTo("Сімейна");
        assertThat(game.getPrice()).isEqualByComparingTo("1450.00");
        assertThat(game.getMinPlayers()).isEqualTo(2);
        assertThat(game.getMaxPlayers()).isEqualTo(4);
        assertThat(game.getPlayTimeMinutes()).isEqualTo(45);
        assertThat(game.getMinAge()).isEqualTo(8);
        assertThat(game.getCoverUrl()).isEqualTo("/covers/azul.jpg");
        assertThat(game.getDescription()).isEqualTo("Опис");
    }
}
