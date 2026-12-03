# Boardgames — магазин настільних ігор

Навчальний проєкт до практичного заняття 2.5 «Складні запити, пагінація і пошук власної
моделі»: backend інтернет-магазину настільних ігор на **Spring Boot 3.4.x, Java 21, Maven**,
**PostgreSQL** (Spring Data JPA) і **Liquibase**.

Що є в проєкті:
- з 2.3: пагінація й сортування, фільтри за жанром і кількістю гравців, VIEW і збережена функція;
- нове на 2.5:
  - **повнотекстовий пошук** (`tsvector` + GIN-індекс + тригер, `@@`, `ts_rank`);
  - **тести репозиторію на `@DataJpaTest`** проти справжнього PostgreSQL у Testcontainers;
  - **видавець як окрема сутність** (`@ManyToOne(fetch = LAZY)`): у логах SQL показано
    проблему **N+1** і як `@EntityGraph` її прибирає.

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
`count_games_by_genre`, стовпець `search_vector` з GIN-індексом і тригером, таблицю `publishers`,
а також вставить 25 стартових ігор. Щоб почати з нуля, виконайте `docker compose down -v`.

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

Поля для сортування: `id`, `title`, `publisher` (за назвою видавця), `genre`, `price`, `minPlayers`,
`maxPlayers`, `playTimeMinutes`, `minAge`.

Приклади `curl` зі справжніми відповідями — у [requests.md](requests.md): дві сторінки переліку,
пошук за кількома словами, фільтр, логи SQL до й після виправлення N+1.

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

Запит у `BoardGameJpaRepository.searchFullTextIds` — **нативний SQL**, бо в JPQL немає `tsvector`,
`@@` і `ts_rank`:

```sql
SELECT id FROM board_games
WHERE search_vector @@ plainto_tsquery('simple', :q)
ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
```

Він повертає лише `id` у порядку релевантності. Самі ігри разом із видавцями дочитує
`findByIdIn` з `@EntityGraph`: на нативний запит граф не діє, а `SELECT *` дав би N+1 (див.
розділ «Видавці й проблема N+1»). Обидва кроки об'єднано в `default`-методі `searchFullText`.

**Чим це краще за `LIKE '%…%'`:**

| | `LIKE '%слово%'` | FTS |
|---|---|---|
| що шукає | підрядок: «Карк» знайде «Каркасон» | цілі слова |
| кілька слів | лише як одну фразу підряд | кожне окремо, між ними «І» |
| релевантність | немає, лише так/ні | `ts_rank` з вагами полів |
| індекс | звичайний B-tree не допомагає з `%` на початку → повний перегляд | GIN-індекс по `tsvector` |

**Обмеження:** вбудованої української конфігурації в PostgreSQL немає, тож використано
`'simple'` без стемінгу. «Стратегії» не знайде «Стратегія»: шукати треба тією самою формою слова.

## Видавці й проблема N+1

Міграція `005-publishers.yaml` — і схеми, і даних:
1. створює таблицю `publishers` з унікальною назвою;
2. переносить у неї 20 різних назв із колишньої колонки `board_games.publisher`;
3. заповнює новий `publisher_id`;
4. додає зовнішній ключ та індекс по ньому;
5. прибирає стару текстову колонку.

У коді це `@ManyToOne(fetch = LAZY) Publisher publisher` у `BoardGame`. API не змінився: у JSON
`publisher` і далі рядок. Маппер читає назву, а адаптер перед збереженням знаходить видавця за
назвою або створює нового.

**N+1.** LAZY означає, що запит ігор читає лише `board_games`, а в `publisher` кладе проксі з
одним id. Маппер для кожної картки бере `getPublisher().getName()`, і Hibernate довантажує кожного
видавця окремим `SELECT`. Справжні логи для `/page?size=10`: **12 запитів** (сторінка + count +
10 видавців) до виправлення і **2** після нього. Деталі — у [requests.md](requests.md#5-проблема-n1-у-логах-sql-і-як-її-прибрано).

**Виправлення** — `@EntityGraph(attributePaths = "publisher")` на методах `BoardGameJpaRepository`:
`findPage`, `findAll(Sort)`, `findById`, `findByGenreIgnoreCaseOrderById`, `findByIdIn`. Hibernate
підтягує видавця тим самим запитом через `LEFT JOIN`. `"publisher"` — назва поля в класі, а не
таблиці. На нативний запит граф не діє, тому пошук розбито на два запити:
- FTS повертає `id` у порядку `ts_rank`;
- `findByIdIn` з графом дочитує ігри разом із видавцями.

**Транзакції.** `open-in-view` вимкнено, тож LAZY-видавця можна прочитати лише всередині
транзакції. Тому `BoardGameServiceImpl` має `@Transactional(readOnly = true)`, а create/update/delete
— `@Transactional`. Під профілем `inmemory` менеджера транзакцій немає, і анотації не діють.

**Сортування `?sort=publisher`.** Сервіс перекладає його на `publisher.name`, тобто сортує за назвою,
а не за `publisher_id`. У `findPage` стоїть явний `LEFT JOIN g.publisher p`. Без нього Hibernate
зробив би для `ORDER BY g.publisher.name` неявний INNER JOIN, і ігри без видавця зникли б зі сторінки.

## Структура

```
com.ua.boardgames
├── domain        BoardGame — @Entity, таблиця board_games
│                 Publisher — @Entity, таблиця publishers (@ManyToOne з боку гри)
├── repository    BoardGameRepository — контракт сховища (порт)
│   │             InMemoryBoardGameRepository — у пам'яті, лише профіль inmemory
│   └── jpa       BoardGameJpaRepository (Spring Data: derived query, @Query JPQL, native)
│                 PublisherJpaRepository — findByName для «знайти або створити»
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
    ├── 004-fts-search-vector.yaml                   tsvector + GIN + тригер
    └── 005-publishers.yaml                          таблиця publishers + FK, перенесення даних
```

### Які запити де

| Метод `BoardGameJpaRepository` | Вид запиту |
|---|---|
| `save`, `deleteById`, `existsById`, … | готові методи `JpaRepository` |
| `findAll(Sort)`, `findById` | готові методи, перевизначені з **`@EntityGraph`** (видавець через JOIN) |
| `findByGenreIgnoreCaseOrderById` | **derived query**: SQL будується з назви методу; `@EntityGraph` |
| `findPage(genre, players, pageable)` | **`@Query` JPQL** з опційними умовами `(:p IS NULL OR …)`, `LEFT JOIN g.publisher` і `countQuery`, повертає `Page`; `@EntityGraph` |
| `searchFullTextIds(q)` | **native SQL**: `@@`, `plainto_tsquery`, `ts_rank` → `id` у порядку релевантності |
| `findByIdIn(ids)` | **derived query** `WHERE id IN (…)`; `@EntityGraph` |
| `searchFullText(q)` | `default`-метод: `searchFullTextIds` + `findByIdIn`, відновлює порядок |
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
  `@BeforeEach` у тій самій транзакції прибирає 25 seed-ігор і створює тестового видавця. Кожен тест
  сам створює ігри через `TestEntityManager.persistAndFlush`, а `flush` потрібен, щоб тригер заповнив
  `search_vector` до нативного пошуку. Після відкату seed знову на місці.

Що перевіряє:
- пагінацію (25 записів, `size=10` → 10 у вмісті, `totalElements=25`, 3 сторінки; друга сторінка
  продовжує першу), сортування за ціною і за назвою видавця (гра без видавця не випадає);
- фільтри (`@Query` за жанром і гравцями, derived query за жанром);
- пошук:
  - знаходить за словом, а не підрядком («Карк» → нічого);
  - кілька слів звужують результат;
  - **збіг у назві вище за збіг в описі** (тест релевантності, ігри створено так, що порядок за id
    дав би протилежний результат);
  - знаходить слово з жанру;
  - не має стемінгу;
  - спецсимволи в запиті не ламають пошук;
- **тригер**: після зміни назви гра шукається за новим словом і не шукається за старим;
- **N+1**: кількість SQL-запитів рахує статистика Hibernate (`hibernate.generate_statistics`):
  - `findAll(Pageable)` без графа: `1 + 3` на 3 ігри різних видавців;
  - `findPage` з графом: `1`;
  - `findById`: `1`;
  - пошук: `2`.

### Інші тести

- `BoardGameRepositoryIntegrationTest` (`@SpringBootTest`): репозиторій через адаптер (пагінація, сортування, фільтри, view, функція).
- `BoardGameApiIntegrationTest`: end-to-end CRUD, `/page` і `/search` через HTTP на справжній БД.
  Після `PUT` пошук бачить нову назву. Дві гри з однаковою назвою видавця посилаються на одного
  видавця. `?sort=publisher` сортує за назвою.
- `LiquibaseMigrationIntegrationTest`: записи в `DATABASECHANGELOG`; таблиця, view, функція, `RESTART WITH`; колонка `tsvector`, GIN-індекс і тригер; `publisher_id` з FK замість текстової колонки.
- `InMemoryProfileTest`: профіль `inmemory` стартує без БД.
- Unit- і slice-тести: `BoardGameServiceImplTest`, `BoardGameControllerTest` (`@WebMvcTest`), `InMemoryBoardGameRepositoryTest`.
