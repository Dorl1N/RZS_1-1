# Boardgames — магазин настільних ігор

Навчальний проєкт до практичного заняття 2.6 «MongoDB на практиці: документна колекція у
власному проєкті»: backend інтернет-магазину настільних ігор на **Spring Boot 3.4.x, Java 21,
Maven**, **PostgreSQL** (Spring Data JPA, **Liquibase**) і **MongoDB** (Spring Data MongoDB).

Що є в проєкті:
- з 2.3: пагінація й сортування, фільтри за жанром і кількістю гравців, VIEW і збережена функція;
- з 2.5: повнотекстовий пошук (`tsvector`, GIN, `ts_rank`), тести на `@DataJpaTest`, видавець
  окремою сутністю і виправлена проблема N+1;
- нове на 2.6:
  - **відгуки до ігор у MongoDB** (`@Document`, `MongoRepository`, похідні методи), а самі ігри
    лишаються в PostgreSQL (**polyglot persistence**);
  - узгодженість двох сховищ у коді: відгук до неіснуючої гри дає `404`, а відгуки видаленої
    гри прибираються з Mongo;
  - **вкладені документи** (відповіді на відгук) і запит за вкладеним полем;
  - тести Mongo-шару проти справжнього MongoDB у **Testcontainers**.

## Запуск

Потрібен Docker.

```bash
docker compose up -d       # PostgreSQL 16 на localhost:5433 (БД/користувач/пароль: boardgames)
                           # + MongoDB 7 на localhost:27017 (база boardgames)
./mvnw spring-boot:run     # застосунок на http://localhost:8080
```

Контейнери називаються `boardgames-2-6-postgres` і `boardgames-2-6-mongo`, у кожного свій том.
Postgres займає порт 5433, як і БД проєктів 2.3 і 2.5, тож одночасно може працювати лише одна з
них. Перед запуском цієї зупиніть ту: `docker compose down` у її теці.

На чистій БД Liquibase сам створить таблицю `board_games`, view `quick_games`, функцію
`count_games_by_genre`, стовпець `search_vector` з GIN-індексом і тригером, таблицю `publishers`,
а також вставить 25 стартових ігор. Щоб почати з нуля, виконайте `docker compose down -v`.

Без БД, на сховищі в пам'яті (відгуків тут немає, бо вони живуть лише в MongoDB):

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
| DELETE | `/api/games/{id}`       | видалити гру → `204 No Content`; `404`, якщо немає. Відгуки гри теж видаляються |
| GET    | `/api/games/{id}/reviews` | відгуки гри, найновіші першими; `404`, якщо гри немає |
| POST   | `/api/games/{id}/reviews` | додати відгук → `201`; `404`, якщо гри немає; `400`, якщо порожні автор чи текст або оцінка поза 1–5 |
| GET    | `/api/reviews/{reviewId}` | один відгук; `404`, якщо немає |
| DELETE | `/api/reviews/{reviewId}` | видалити відгук → `204`; `404`, якщо немає |
| POST   | `/api/reviews/{reviewId}/replies` | відповісти на відгук (вкладений документ) → `201` з оновленим відгуком |
| GET    | `/api/reviews?replyAuthor=` | відгуки, під якими є відповідь цього автора |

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

## Відгуки в MongoDB (2.6)

Відгук гравця про гру — документ колекції `reviews`:

```js
{
  "_id": ObjectId("6b18fb8b72bc4c2c206bdae7"),
  "gameId": 1,
  "author": "Олена",
  "rating": 5,
  "text": "Грали втрьох, ідеально на вечір",
  "playersCount": 3,
  "tags": ["з дітьми", "швидка"],
  "createdAt": ISODate("2026-12-09T06:56:11.554Z"),
  "replies": [ { "author": "Петро", "text": "Згоден, утрьох найкраще", "createdAt": ISODate("…") } ]
}
```

### Чому відгуки в Mongo, а каталог у Postgres

**Каталог ігор лишається в PostgreSQL.** Структура там стала й однакова для всіх ігор. Ігри
пов'язані з видавцями зовнішнім ключем, а пошук, фільтри, сортування, VIEW і функція — це
реляційні запити. Ціни й залишки потребують транзакцій і обмежень цілісності.

**Відгуки краще лягають у документ:**
- **Гнучкі поля.** `playersCount` і `tags` необов'язкові, а набір міток у кожного відгуку свій.
  Нове поле (скажімо, «тривалість партії» чи фото) можна просто почати писати, без міграції
  Liquibase і без `ALTER TABLE` на великій таблиці. Старі документи без поля читаються як є.
- **Вкладена структура.** Відповіді лежать масивом усередині відгуку. Увесь відгук з
  обговоренням читається одним запитом за `_id`, без другої таблиці й без `JOIN`.
- **Відгук читається і пишеться цілком.** Ніхто не рахує суми й не будує складних звітів через
  кілька відгуків, а транзакція між відгуком і грою не потрібна.
- **Обсяг.** Відгуків значно більше, ніж ігор, і вони лише додаються. Їх можна масштабувати
  окремо від каталогу.

### Узгодженість двох сховищ

Між PostgreSQL і MongoDB немає зовнішнього ключа: `gameId` у відгуку — звичайне поле, і жодна
з двох БД не знає про іншу. Тож цілісність тримає застосунок:
- **Додавання.** `ReviewServiceImpl.add` спершу питає PostgreSQL (`existsById`). Якщо гри немає,
  виходить `404`, і в Mongo нічого не пишеться. Перелік відгуків для неіснуючої гри теж дає `404`.
- **Видалення гри.** `BoardGameServiceImpl.delete` публікує подію `BoardGameDeletedEvent`.
  `ReviewCleanupListener` (`@TransactionalEventListener(AFTER_COMMIT)`) видаляє відгуки гри з
  Mongo лише після того, як видалення в PostgreSQL закомічено. Якщо транзакція відкотиться,
  відгуки лишаться.
- **Межі.** Атомарної транзакції через дві БД тут немає. Якщо застосунок впаде між комітом у
  Postgres і чисткою в Mongo, відгуки-сироти лишаться. Так само між перевіркою `existsById` і
  збереженням відгуку гру може видалити інший запит. Для навчального проєкту це прийнятно;
  у продакшні таке закривають періодичною чисткою сиріт або outbox-патерном.

### Як це зроблено

- `domain/Review` — **`@Document("reviews")`**. Поле з **`@Id`** мапиться на `_id`; тип `String`,
  бо `_id` — це ObjectId, який Spring Data показує рядком. **`@Indexed`** на `gameId` разом із
  `spring.data.mongodb.auto-index-creation: true` створює індекс: вибірка відгуків гри йде через
  `IXSCAN`, а не перебором колекції.
- `domain/Reply` — record, **вкладений документ** у масиві `replies`.
- `repository/mongo/ReviewRepository extends MongoRepository<Review, String>` дає готовий CRUD.
  **Похідні методи:**
  - `findByGameIdOrderByCreatedAtDescIdDesc(gameId)` — відгуки гри, найновіші першими. Друге
    сортування за `_id` розводить відгуки з однаковим часом;
  - `findByRepliesAuthor(author)` — запит **за вкладеним полем**: `{"replies.author": …}`;
  - `deleteByGameId(gameId)` — чистка відгуків видаленої гри.
- `ReviewRepositoryCustom.pushReply` (реалізація через `MongoTemplate`) додає відповідь
  операцією `$push`. Вона атомарна на рівні документа, тож дві одночасні відповіді не затирають
  одна одну, як могло б статися з «прочитати → додати в список → `save`».
- Назовні віддаємо `ReviewDto`, а не документ; вхідні `ReviewRequest` і `ReplyRequest`
  перевіряються `@Valid` (`@NotBlank`, `@Min`/`@Max`). `400` формує стандартна сторінка помилки
  Spring Boot; `server.error.include-binding-errors: always` додає в тіло список порушень.
- Час створення береться з бін-а `Clock` і обрізається до мілісекунд: саме таку точність має
  дата в MongoDB.

## Структура

```
com.ua.boardgames
├── domain        BoardGame — @Entity, таблиця board_games
│                 Publisher — @Entity, таблиця publishers (@ManyToOne з боку гри)
│                 Review — @Document, колекція reviews у MongoDB; Reply — вкладений документ
├── repository    BoardGameRepository — контракт сховища (порт)
│   │             InMemoryBoardGameRepository — у пам'яті, лише профіль inmemory
│   └── jpa       BoardGameJpaRepository (Spring Data: derived query, @Query JPQL, native)
│                 PublisherJpaRepository — findByName для «знайти або створити»
│   │             JpaBoardGameRepositoryAdapter — @Primary реалізація контракту поверх JPA
│   └── mongo     ReviewRepository (MongoRepository + похідні методи)
│                 ReviewRepositoryCustom(Impl) — атомарний $push відповіді через MongoTemplate
├── service       BoardGameService + BoardGameServiceImpl
│   │             ReviewService + ReviewServiceImpl — перевіряє гру в Postgres, пише в Mongo
│   └── mapper    BoardGameMapper: BoardGame ↔ DTO, Page → PageDto; ReviewMapper
├── web           BoardGameController, ReviewController
│   └── dto       BoardGameCardDto, BoardGameDetailDto, BoardGameRequest,
│                 PageDto, QuickGameDto, GenreCountDto,
│                 ReviewRequest, ReviewDto, ReplyRequest, ReplyDto
├── event         BoardGameDeletedEvent + ReviewCleanupListener (чистка відгуків після коміту)
├── exception     BoardGameNotFoundException, ReviewNotFoundException → 404
└── config        BoardGameSeeder — 5 стартових ігор для профілю inmemory; ClockConfig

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

Потрібен запущений Docker: тести самі піднімають PostgreSQL і MongoDB через **Testcontainers**.
Запущений `docker compose` для них не потрібен. 112 тестів.

Автономність перевірено прогоном у випадковому порядку класів і методів:

```bash
./mvnw test -Djunit.jupiter.testmethod.order.default='org.junit.jupiter.api.MethodOrderer$Random' \
            -Djunit.jupiter.testclass.order.default='org.junit.jupiter.api.ClassOrderer$Random'
```

### Тести Mongo-шару (2.6)

- **`ReviewRepositoryMongoTest`** — `@DataMongoTest` (лише Spring Data MongoDB, без вебу й
  Postgres) + `@Container @ServiceConnection MongoDBContainer("mongo:7")`. `@BeforeEach` чистить
  колекцію. Перевіряє: `save` дає ObjectId і зберігає всі поля; «сирий» BSON-документ має `_id`;
  необов'язкові поля можуть бути відсутні; похідний метод повертає лише відгуки гри, найновіші
  першими (і за однакового часу); відповіді лежать усередині того самого документа; `$push` до
  неіснуючого відгуку; запит за вкладеним полем; `deleteByGameId`; індекс із `@Indexed`.
- **`ReviewApiIntegrationTest`** — `@SpringBootTest` + MockMvc, обидві БД справжні (Postgres і Mongo
  у спільному `AbstractIntegrationTest`). `@BeforeEach` чистить і таблицю ігор, і колекцію.
  Перевіряє: додати два відгуки → `GET` повертає 2, найновіший перший; `404` на відгук до
  неіснуючої гри, і в Mongo нічого не з'явилось; `400` на порожній текст і оцінку 6; `GET`/`DELETE`
  відгуку; відповідь і пошук за її автором; після `DELETE` гри її відгуки зникають із Mongo.
- **`ReviewServiceImplTest`** — unit: обидва репозиторії замокано, годинник фіксований.
  Перевіряє, що при відсутній грі Mongo не чіпається.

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
- `InMemoryProfileTest`: профіль `inmemory` стартує без БД (і без MongoDB).
- Unit- і slice-тести: `BoardGameServiceImplTest`, `BoardGameControllerTest` (`@WebMvcTest`), `InMemoryBoardGameRepositoryTest`.
