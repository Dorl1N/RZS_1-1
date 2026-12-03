# Boardgames — магазин настільних ігор

Навчальний проєкт до практичного заняття 1.3 «Самостійний CRUD власної сутності»: backend
інтернет-магазину настільних ігор на **Spring Boot 3.4.x, Java 21, Maven**. Повний CRUD сутності
`BoardGame` у пам'яті, фільтр за жанром і валідація вхідних даних.

## Запуск

```bash
./mvnw spring-boot:run
```

Застосунок стартує на `http://localhost:8080`. Дані зберігаються в пам'яті й після
перезапуску повертаються до 5 стартових ігор.

## Сутність `BoardGame`

| Поле | Тип | Опис |
|---|---|---|
| `id` | `Long` | призначає сервер |
| `title` | `String` | назва |
| `publisher` | `String` | видавець |
| `genre` | `String` | жанр (для фільтра): Сімейна, Стратегія, Вечірня… |
| `price` | `BigDecimal` | ціна, грн |
| `minPlayers`, `maxPlayers` | `Integer` | кількість гравців |
| `playTimeMinutes` | `Integer` | тривалість партії |
| `minAge` | `Integer` | вік від |
| `coverUrl` | `String` | обкладинка |
| `description` | `String` | опис |

## Ендпоінти

| Метод  | Шлях                     | Відповідь                                              |
|--------|--------------------------|--------------------------------------------------------|
| GET    | `/api/games`             | перелік карток ігор (`BoardGameCardDto`)               |
| GET    | `/api/games?genre=…`     | перелік, відфільтрований за жанром (без урахування регістру) |
| GET    | `/api/games/{id}`        | одна гра з деталями (`BoardGameDetailDto`); `404`, якщо немає |
| POST   | `/api/games`             | створити гру з `BoardGameRequest` → `201 Created`; `400` — невалідне тіло |
| PUT    | `/api/games/{id}`        | оновити гру → `200 OK`; `404`, якщо немає; `400` — невалідне тіло |
| DELETE | `/api/games/{id}`        | видалити гру → `204 No Content`; `404`, якщо немає     |

Приклади `curl` для всіх операцій і для порушень валідації — у [requests.md](requests.md).

## Валідація

Правила записано анотаціями Bean Validation у `BoardGameRequest` (`@NotBlank`, `@NotNull`,
`@Positive`, `@PositiveOrZero`, а `@AssertTrue` перевіряє, що `maxPlayers ≥ minPlayers`).
Перевірку вмикає `@Valid` у контролері. Невалідне тіло отримує `400 Bad Request` з переліком
полів у масиві `errors`, і сервіс у такому разі не викликається.

## Структура

```
com.ua.boardgames
├── domain        BoardGame — доменна модель (без анотацій Spring)
├── repository    BoardGameRepository (інтерфейс) + InMemoryBoardGameRepository
├── service       BoardGameService (інтерфейс) + BoardGameServiceImpl
│   └── mapper    BoardGameMapper: BoardGame ↔ DTO
├── web           BoardGameController
│   └── dto       BoardGameCardDto, BoardGameDetailDto (вихідні),
│                 BoardGameRequest (вхідний, без id, з правилами валідації)
├── exception     BoardGameNotFoundException → 404
└── config        BoardGameSeeder — стартові 5 ігор
```

## Тести

```bash
./mvnw test
```

- `BoardGameServiceImplTest`: сервіс із замоканим репозиторієм.
- `BoardGameControllerTest` (`@WebMvcTest`): коди відповіді, фільтр, 404, а також 400 для невалідного тіла без виклику сервісу.
- `BoardGameRequestValidationTest`: правила `BoardGameRequest` через `Validator`, без Spring.
