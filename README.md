# Boardgames — магазин настільних ігор

Навчальний проєкт до практичного заняття 2.3: backend інтернет-магазину настільних ігор
на **Spring Boot 3.4.x, Java 21, Maven**. Повний CRUD із модуля 1 тепер працює на
**PostgreSQL** (Spring Data JPA). Схему й стартові дані створює **Liquibase**. Перелік
має **пагінацію й сортування**.

## Запуск

Потрібен Docker.

```bash
docker compose up -d       # PostgreSQL 16 на localhost:5433 (БД/користувач/пароль: boardgames)
./mvnw spring-boot:run     # застосунок на http://localhost:8080
```

На чистій БД Liquibase сам створить таблицю `board_games`, view `quick_games`, функцію
`count_games_by_genre` і вставить 25 стартових ігор. Дані зберігаються в Docker-томі між
перезапусками. Щоб почати з нуля, виконайте `docker compose down -v`.

Без БД, на сховищі в пам'яті:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory
```

## Ендпоінти

| Метод  | Шлях                    | Відповідь |
|--------|-------------------------|-----------|
| GET    | `/api/games/page`       | сторінка карток `PageDto<BoardGameCardDto>`: `?page=` (з 0), `?size=` (типово 10), `?sort=поле[,asc\|desc]` (типово `id`); фільтри `?genre=` (без урахування регістру) і `?players=` |
| GET    | `/api/games`            | перелік усіх карток без пагінації, `?genre=` — фільтр за жанром |
| GET    | `/api/games/quick`      | ігри до 30 хвилин — SQL-view `quick_games` |
| GET    | `/api/games/count?genre=` | кількість ігор жанру — збережена функція `count_games_by_genre` |
| GET    | `/api/games/{id}`       | одна гра з деталями; `404`, якщо немає |
| POST   | `/api/games`            | створити гру → `201 Created` |
| PUT    | `/api/games/{id}`       | оновити гру → `200 OK`; `404`, якщо немає |
| DELETE | `/api/games/{id}`       | видалити гру → `204 No Content`; `404`, якщо немає |

Поля для сортування: `id`, `title`, `publisher`, `genre`, `price`, `minPlayers`, `maxPlayers`,
`playTimeMinutes`, `minAge`.

Приклади `curl` зі справжніми відповідями, зокрема дві різні сторінки переліку, — у
[requests.md](requests.md).

## Структура

```
com.ua.boardgames
├── domain        BoardGame — @Entity, таблиця board_games
├── repository    BoardGameRepository — контракт сховища (порт)
│   │             InMemoryBoardGameRepository — у пам'яті, лише профіль inmemory
│   └── jpa       BoardGameJpaRepository (Spring Data: derived query, @Query JPQL, native)
│                 JpaBoardGameRepositoryAdapter — @Primary реалізація контракту поверх JPA
├── service       BoardGameService + BoardGameServiceImpl
│   └── mapper    BoardGameMapper: BoardGame ↔ DTO, Page → PageDto
├── web           BoardGameController
│   └── dto       BoardGameCardDto, BoardGameDetailDto, BoardGameRequest,
│                 PageDto, QuickGameDto, GenreCountDto
├── exception     BoardGameNotFoundException → 404
└── config        BoardGameSeeder — 5 стартових ігор для профілю inmemory

resources/db/changelog
├── db.changelog-master.yaml
└── changes
    ├── 001-create-board-games.yaml                  createTable
    ├── 002-seed-board-games.yaml                    25 × insert + RESTART WITH 26
    └── 003-quick-games-view-and-count-function.yaml createView + CREATE FUNCTION
```

### Як сховище замінили без змін у сервісі й контролері (DIP)

Сервіс залежить лише від інтерфейсу `BoardGameRepository`. Для PostgreSQL додано нову
реалізацію `JpaBoardGameRepositoryAdapter`, яка делегує виклики в Spring Data
`BoardGameJpaRepository`. Стара `InMemoryBoardGameRepository` перейшла під профіль
`inmemory`. Коміт «2.3: сховище ігор на PostgreSQL» не змінює жодного файлу в `service/`
і `web/`:

```bash
git show --stat HEAD~1 -- src/main/java/com/ua/boardgames/service src/main/java/com/ua/boardgames/web
```

### Які запити де

| Метод `BoardGameJpaRepository` | Вид запиту |
|---|---|
| `findAll`, `findById`, `save`, `deleteById`, … | готові методи `JpaRepository` |
| `findByGenreIgnoreCaseOrderById` | **derived query**: SQL будується з назви методу |
| `findPage(genre, players, pageable)` | **`@Query` JPQL** з опційними умовами `(:p IS NULL OR …)` і `countQuery`, повертає `Page` |
| `findQuickGamesView()` | **native SQL** до view `quick_games` |
| `countByGenreFunction(genre)` | **native SQL**: `SELECT count_games_by_genre(:genre)` |

## Тести

```bash
./mvnw test
```

Потрібен запущений Docker: інтеграційні тести самі піднімають PostgreSQL через **Testcontainers**
(один контейнер на весь прогін, див. `AbstractIntegrationTest`). Запущений `docker compose`
для тестів не потрібен.

- `BoardGameRepositoryIntegrationTest`: пагінація (25 записів, `size=10` дає 10 елементів і `totalElements=25`), сортування, фільтри, view, функція.
- `BoardGameApiIntegrationTest`: end-to-end CRUD і `/page` через HTTP на справжній БД.
- `LiquibaseMigrationIntegrationTest`: записи в `DATABASECHANGELOG`, таблиця, view, функція, `RESTART WITH`.
- `InMemoryProfileTest`: профіль `inmemory` стартує без БД.
- Unit- і slice-тести: `BoardGameServiceImplTest`, `BoardGameControllerTest` (`@WebMvcTest`, як `?page=&size=&sort=` стає `Pageable`), `InMemoryBoardGameRepositoryTest`.

Інтеграційні тести автономні: `@BeforeEach` очищає таблицю, і кожен тест сам створює свої дані.
