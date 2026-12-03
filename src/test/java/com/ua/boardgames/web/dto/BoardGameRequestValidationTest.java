package com.ua.boardgames.web.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UNIT-тест правил валідації {@link BoardGameRequest}: Bean Validation без Spring.
 * Перевіряємо, які поля й з якими повідомленнями порушено.
 */
class BoardGameRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private BoardGameRequest valid() {
        return new BoardGameRequest("Азул", "Plan B Games", "Сімейна", new BigDecimal("1450.00"),
                2, 4, 45, 8, "/covers/azul.jpg", "Опис");
    }

    private Set<String> violatedFields(BoardGameRequest request) {
        return validator.validate(request).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void validRequest_hasNoViolations() {
        assertThat(validator.validate(valid())).isEmpty();
    }

    @Test
    void optionalFieldsMayBeNull() {
        BoardGameRequest r = new BoardGameRequest("Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 2, 4, null, null, null, null);

        assertThat(validator.validate(r)).isEmpty();
    }

    @Test
    void blankTextAndNonPositiveNumbers_areRejected() {
        BoardGameRequest r = new BoardGameRequest(" ", "", null, new BigDecimal("-1"),
                0, 4, 0, -1, null, null);

        assertThat(violatedFields(r)).containsExactlyInAnyOrder(
                "title", "publisher", "genre", "price", "minPlayers", "playTimeMinutes", "minAge");
    }

    @Test
    void missingRequiredFields_areRejected() {
        BoardGameRequest r = new BoardGameRequest("Азул", "Plan B Games", "Сімейна",
                null, null, null, null, null, null, null);

        assertThat(violatedFields(r)).containsExactlyInAnyOrder("price", "minPlayers", "maxPlayers");
    }

    @Test
    void maxPlayersLessThanMin_isRejectedWithMessage() {
        BoardGameRequest r = new BoardGameRequest("Азул", "Plan B Games", "Сімейна",
                new BigDecimal("1450.00"), 4, 2, 45, 8, null, null);

        Set<ConstraintViolation<BoardGameRequest>> violations = validator.validate(r);

        assertThat(violations).hasSize(1);
        ConstraintViolation<BoardGameRequest> v = violations.iterator().next();
        assertThat(v.getPropertyPath().toString()).isEqualTo("playersRangeValid");
        assertThat(v.getMessage()).isEqualTo("maxPlayers має бути не меншим за minPlayers");
    }
}
