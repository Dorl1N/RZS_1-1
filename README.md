# Boardgames — магазин настільних ігор

Навчальний проєкт до практичного заняття 2.5 «Складні запити, пагінація і пошук власної
моделі»: backend інтернет-магазину настільних ігор на **Spring Boot 3.4.x, Java 21, Maven**,
**PostgreSQL** (Spring Data JPA) і **Liquibase**.

Що є в проєкті:
- з 2.3: пагінація й сортування, фільтри за жанром і кількістю гравців, VIEW і збережена функція;
- нове на 2.5: **повнотекстовий пошук** (`tsvector` + GIN-індекс + тригер, `@@`, `ts_rank`)
  і **тести репозиторію на `@DataJpaTest`** проти справжнього PostgreSQL у Testcontainers.

## Запуск

Потрібен Docker.

```bash
docker compose up -d       # PostgreSQL 16 на localhost:5433 (БД/користувач/пароль: boardgames)
./mvnw spring-boot:run     # застосунок на http://localhost:8080
```

Контейнер називається `boardgames-2-5-postgres` і має власний том, окремо від БД проєкту 2.3.
Порт у них спільний (5433), тож одночасно може працювати лише одна з цих БД. Перед запуском цієї
зупиніть ту: `docker compose down` у теці `RZS_2-3`.

На чистій БД Liquibase сам створить таблицю `board_games`, view `quick_games`, функцію
`count_games_by_genre`, стовпець `search_vector` з GIN-індексом і тригером, а також вставить
25 стартових ігор. Щоб почати з нуля, виконайте `docker compose down -v`.

Без БД, на сховищі в пам'яті:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory
```

## Ендпоінти

| Метод  | Шлях                    | Відповідь |
|--------|-------------------------|-----------|
| GET    | `/api/games/page`       | сторінка карток `PageDto<BoardGameCardDto>`: `?page=` (з 0), `?size=` (типово 10), `?sort=поле[,asc\|desc]` (типово `id`); фільтри `?genre=` (без урахування регістру) і `?players=` |
| GET    | `/api/games/search?q=`  | повнотекстовий пошук за словами в назві, жанрі й описі; найрелевантніші першими |
| GET    | `/api/games`            | перелік усіх карток без пагінації, `?genre=` — фільтр за жанром |
| GET    | `/api/games/quick`      | ігри до 30 хвилин — SQL-view `quick_games` |
| GET    | `/api/games/count?genre=` | кількість ігор жанру — збережена функція `count_games_by_genre` |
| GET    | `/api/games/{id}`       | одна гра з деталями; `404`, якщо немає |
| POST   | `/api/games`            | створити гру → `201 Created` |
| PUT    | `/api/games/{id}`       | оновити гру → `200 OK`; `404`, якщо немає |
| DELETE | `/api/games/{id}`       | видалити гру → `204 No Content`; `404`, якщо немає |

Поля для сортування: `id`, `title`, `publisher`, `genre`, `price`, `minPlayers`, `maxPlayers`,
`playTimeMinutes`, `minAge`.

Приклади `curl` зі справжніми відповідями (дві сторінки переліку, пошук за кількома словами,
фільтр) — у [requests.md](requests.md).

## Повнотекстовий пошук

Міграція `004-fts-search-vector.yaml`, новий changeSet:

1. стовпець `search_vector tsvector`;
2. функція `board_games_search_vector(title, genre, description)`. Вектор має ваги:
   назва **A**, жанр **B**, опис **C**. Конфігурація `'simple'`;
3. заповнення вектора для наявних рядків;
4. **GIN-індекс** `idx_board_games_search_vector`;
5. **тригер** `BEFORE INSERT OR UPDATE OF title, genre, description`, що перераховує вектор.
   Початкове заповнення й тригер викликають ту саму функцію, тож не можуть розійтися.

`search_vector` не мапиться в `@Entity`: `ddl-auto: validate` перевіряє лише колонки сутності.

Запит у `BoardGameJpaRepository.searchFullText` — **нативний SQL**, бо в JPQL немає `tsvector`,
`@@` і `ts_rank`:

```sql
SELECT * FROM board_games
WHERE search_vector @@ plainto_tsquery('simple', :q)
ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
```

**Чим це краще за `LIKE '%…%'`:**

| | `LIKE '%слово%'` | FTS |
|---|---|---|
| що шукає | підрядок: «Карк» знайде «Каркасон» | цілі слова |
| кілька слів | лише як одну фразу підряд | кожне окремо, між ними «І» |
| релевантність | немає, лише так/ні | `ts_rank` з вагами полів |
| індекс | звичайний B-tree не допомагає з `%` на початку → повний перегляд | GIN-індекс по `tsvector` |

**Обмеження:** вбудованої української конфігурації в PostgreSQL немає, тож використано
`'simple'` без стемінгу. «Стратегії» не знайде «Стратегія»: шукати треба тією самою формою слова.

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
    ├── 003-quick-games-view-and-count-function.yaml createView + CREATE FUNCTION
    └── 004-fts-search-vector.yaml                   tsvector + GIN + тригер
```

### Які запити де

| Метод `BoardGameJpaRepository` | Вид запиту |
|---|---|
| `findAll`, `findById`, `save`, `deleteById`, … | готові методи `JpaRepository` |
| `findByGenreIgnoreCaseOrderById` | **derived query**: SQL будується з назви методу |
| `findPage(genre, players, pageable)` | **`@Query` JPQL** з опційними умовами `(:p IS NULL OR …)` і `countQuery`, повертає `Page` |
| `searchFullText(q)` | **native SQL**: `@@`, `plainto_tsquery`, `ts_rank` |
| `findQuickGamesView()` | **native SQL** до view `quick_games` |
| `countByGenreFunction(genre)` | **native SQL**: `SELECT count_games_by_genre(:genre)` |

## Тести

```bash
./mvnw test
```

Потрібен запущений Docker: тести самі піднімають PostgreSQL через **Testcontainers**.
Запущений `docker compose` для них не потрібен.

### `BoardGameJpaRepositoryDataJpaTest` — тест репозиторію на рівні БД

```java
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class BoardGameJpaRepositoryDataJpaTest {
    @Container @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
```

- **`@DataJpaTest`** піднімає лише JPA-зріз: сутності, Spring Data репозиторії, datasource і Liquibase.
  Сервісів, контролерів і адаптера немає, тож перевіряється саме `BoardGameJpaRepository`.
- **`@AutoConfigureTestDatabase(replace = NONE)`**: без цього `@DataJpaTest` підмінив би БД вбудованою
  в пам'яті. На ній не працюють `tsvector`, `@@`, `ts_rank`, тригер і міграції під PostgreSQL.
- **`@Container` + `@ServiceConnection`**: Testcontainers запускає `postgres:16-alpine`, а Spring Boot
  сам бере з нього адресу, логін і пароль.
- **Автономність.** Кожен тест іде в транзакції, яку `@DataJpaTest` відкочує наприкінці.
  `@BeforeEach` у тій самій транзакції прибирає 25 seed-ігор. Кожен тест сам створює ігри через
  `TestEntityManager.persistAndFlush`, а `flush` потрібен, щоб тригер заповнив `search_vector` до
  нативного пошуку. Після відкату seed знову на місці.

Що перевіряє:
- пагінацію (25 записів, `size=10` → 10 у вмісті, `totalElements=25`, 3 сторінки; друга сторінка
  продовжує першу) і сортування за ціною;
- фільтри (`@Query` за жанром і гравцями, derived query за жанром);
- пошук:
  - знаходить за словом, а не підрядком («Карк» → нічого);
  - кілька слів звужують результат;
  - **збіг у назві вище за збіг в описі** (тест релевантності, ігри створено так, що порядок за id
    дав би протилежний результат);
  - знаходить слово з жанру;
  - не має стемінгу;
  - спецсимволи в запиті не ламають пошук;
- **тригер**: після зміни назви гра шукається за новим словом і не шукається за старим.

### Інші тести

- `BoardGameRepositoryIntegrationTest` (`@SpringBootTest`): репозиторій через адаптер (пагінація, сортування, фільтри, view, функція).
- `BoardGameApiIntegrationTest`: end-to-end CRUD, `/page` і `/search` через HTTP на справжній БД; після `PUT` пошук бачить нову назву.
- `LiquibaseMigrationIntegrationTest`: записи в `DATABASECHANGELOG`; таблиця, view, функція, `RESTART WITH`; колонка `tsvector`, GIN-індекс і тригер.
- `InMemoryProfileTest`: профіль `inmemory` стартує без БД.
- Unit- і slice-тести: `BoardGameServiceImplTest`, `BoardGameControllerTest` (`@WebMvcTest`), `InMemoryBoardGameRepositoryTest`.
