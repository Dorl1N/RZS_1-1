# Приклади запитів (практичні 2.5 і 2.6)

Нижче — справжні відповіді застосунку на **чистій** БД. На ній Liquibase створює таблицю
`board_games`, вставляє 25 стартових ігор, додає повнотекстовий пошук (міграція 004) і виносить
видавців в окрему таблицю (міграція 005).

Нове на 2.6:
- **розділ 12** — відгуки до ігор у MongoDB: додавання, перелік (найновіші першими), `404` на
  відгук до неіснуючої гри, `400` на порожній текст, відповіді (вкладені документи), запит за
  вкладеним полем, як документ виглядає в самій MongoDB, чистка відгуків після видалення гри.

> Розділи 1–11 записано ще на 2.5, розділ 12 — на 2.6. Контейнер Postgres тепер називається
> `boardgames-2-6-postgres`. З 2.6 також увімкнено `server.error.include-message: always`, тож
> тіло помилки містить текст (`"message":"Гру з id=999 не знайдено"`).

Нове на 2.5:
- **розділ 4** — повнотекстовий пошук;
- **розділ 5** — проблема N+1 у логах SQL і як її прибрано.

Пагінація (розділ 1), сортування (2) і фільтри (3) лишилися з 2.3.

```bash
docker compose up -d          # PostgreSQL 16 на localhost:5433 + MongoDB 7 на localhost:27017
./mvnw spring-boot:run        # застосунок на localhost:8080
```

> Кирилицю в параметрах передаємо через `curl -G ... --data-urlencode "genre=…"`. Якщо
> вставити її в URL «сирою», вбудований Tomcat відповість `400 Bad Request`.

---

## 1. Пагінація: дві різні сторінки переліку

`GET /api/games/page?page=&size=&sort=`. Spring збирає з цих параметрів `Pageable`,
репозиторій повертає `Page<BoardGame>`, а сервіс перетворює його на власний `PageDto`.

### Сторінка 0 (перша)

```bash
curl "http://localhost:8080/api/games/page?page=0&size=10"
```

```json
{
  "content": [
    {"id":1,"title":"Каркасон","publisher":"Hans im Glück","price":1150.00,"coverUrl":"/covers/carcassonne.jpg"},
    {"id":2,"title":"Колонізатори","publisher":"KOSMOS","price":1690.00,"coverUrl":"/covers/catan.jpg"},
    {"id":3,"title":"Діксіт","publisher":"Libellud","price":1290.00,"coverUrl":"/covers/dixit.jpg"},
    {"id":4,"title":"Кодові імена","publisher":"Czech Games Edition","price":690.00,"coverUrl":"/covers/codenames.jpg"},
    {"id":5,"title":"Квиток на потяг: Європа","publisher":"Days of Wonder","price":1990.00,"coverUrl":"/covers/ticket-to-ride-europe.jpg"},
    {"id":6,"title":"Азул","publisher":"Plan B Games","price":1450.00,"coverUrl":"/covers/azul.jpg"},
    {"id":7,"title":"Пандемія","publisher":"Z-Man Games","price":1590.00,"coverUrl":"/covers/pandemic.jpg"},
    {"id":8,"title":"Тераформування Марса","publisher":"FryxGames","price":2490.00,"coverUrl":"/covers/terraforming-mars.jpg"},
    {"id":9,"title":"Крила","publisher":"Stonemaier Games","price":2290.00,"coverUrl":"/covers/wingspan.jpg"},
    {"id":10,"title":"7 чудес","publisher":"Repos Production","price":1790.00,"coverUrl":"/covers/7-wonders.jpg"}
  ],
  "page": 0,
  "size": 10,
  "totalElements": 25,
  "totalPages": 3
}
```

### Сторінка 1 (друга)

```bash
curl "http://localhost:8080/api/games/page?page=1&size=10"
```

```json
{
  "content": [
    {"id":11,"title":"Розкіш","publisher":"Space Cowboys","price":1190.00,"coverUrl":"/covers/splendor.jpg"},
    {"id":12,"title":"Доббль","publisher":"Zygomatic","price":450.00,"coverUrl":"/covers/dobble.jpg"},
    {"id":13,"title":"Вибухові кошенята","publisher":"Exploding Kittens","price":590.00,"coverUrl":"/covers/exploding-kittens.jpg"},
    {"id":14,"title":"Агрікола","publisher":"Lookout Games","price":2190.00,"coverUrl":"/covers/agricola.jpg"},
    {"id":15,"title":"Кінгдоміно","publisher":"Blue Orange","price":790.00,"coverUrl":"/covers/kingdomino.jpg"},
    {"id":16,"title":"Печворк","publisher":"Lookout Games","price":890.00,"coverUrl":"/covers/patchwork.jpg"},
    {"id":17,"title":"Джайпур","publisher":"Space Cowboys","price":790.00,"coverUrl":"/covers/jaipur.jpg"},
    {"id":18,"title":"Ханабі","publisher":"Cocktail Games","price":390.00,"coverUrl":"/covers/hanabi.jpg"},
    {"id":19,"title":"Містеріум","publisher":"Libellud","price":1690.00,"coverUrl":"/covers/mysterium.jpg"},
    {"id":20,"title":"Корені","publisher":"Leder Games","price":2590.00,"coverUrl":"/covers/root.jpg"}
  ],
  "page": 1,
  "size": 10,
  "totalElements": 25,
  "totalPages": 3
}
```

### Сторінка 2 (остання, неповна: 25 = 10 + 10 + 5)

```bash
curl "http://localhost:8080/api/games/page?page=2&size=10"
```

```json
{
  "content": [
    {"id":21,"title":"Уно","publisher":"Mattel","price":290.00,"coverUrl":"/covers/uno.jpg"},
    {"id":22,"title":"Каскадія","publisher":"Flatout Games","price":1390.00,"coverUrl":"/covers/cascadia.jpg"},
    {"id":23,"title":"Дюна: Імперія","publisher":"Dire Wolf","price":2390.00,"coverUrl":"/covers/dune-imperium.jpg"},
    {"id":24,"title":"Тільки одне","publisher":"Repos Production","price":790.00,"coverUrl":"/covers/just-one.jpg"},
    {"id":25,"title":"Екіпаж","publisher":"KOSMOS","price":490.00,"coverUrl":"/covers/the-crew.jpg"}
  ],
  "page": 2,
  "size": 10,
  "totalElements": 25,
  "totalPages": 3
}
```

Без параметрів (`/api/games/page`) діє `@PageableDefault(size = 10, sort = "id")`, тобто
`page=0`, `size=10`, сортування за `id`. Сортування за замовчуванням потрібне: без
`ORDER BY` PostgreSQL не гарантує порядок рядків, і записи могли б «перескакувати» між сторінками.

## 2. Сортування

Найдорожчі ігри, 5 на сторінці:

```bash
curl "http://localhost:8080/api/games/page?size=5&sort=price,desc"
```

```json
{
  "content": [
    {"id":20,"title":"Корені","publisher":"Leder Games","price":2590.00,"coverUrl":"/covers/root.jpg"},
    {"id":8,"title":"Тераформування Марса","publisher":"FryxGames","price":2490.00,"coverUrl":"/covers/terraforming-mars.jpg"},
    {"id":23,"title":"Дюна: Імперія","publisher":"Dire Wolf","price":2390.00,"coverUrl":"/covers/dune-imperium.jpg"},
    {"id":9,"title":"Крила","publisher":"Stonemaier Games","price":2290.00,"coverUrl":"/covers/wingspan.jpg"},
    {"id":14,"title":"Агрікола","publisher":"Lookout Games","price":2190.00,"coverUrl":"/covers/agricola.jpg"}
  ],
  "page": 0,
  "size": 5,
  "totalElements": 25,
  "totalPages": 5
}
```

За назвою за абеткою (`asc` можна не писати, це типовий напрям):

```bash
curl "http://localhost:8080/api/games/page?size=5&sort=title"
```

Перші 5 назв: `7 чудес`, `Агрікола`, `Азул`, `Вибухові кошенята`, `Джайпур`.

Кілька полів: параметр `sort` повторюють, наприклад `?sort=genre&sort=price,desc`
(спершу за жанром, а всередині жанру від дорожчих до дешевших).

## 3. Фільтри разом із пагінацією

### За жанром (без урахування регістру), від дешевших

```bash
curl -G "http://localhost:8080/api/games/page" \
  --data-urlencode "genre=вечірня" --data-urlencode "sort=price"
```

```json
{
  "content": [
    {"id":21,"title":"Уно","publisher":"Mattel","price":290.00,"coverUrl":"/covers/uno.jpg"},
    {"id":12,"title":"Доббль","publisher":"Zygomatic","price":450.00,"coverUrl":"/covers/dobble.jpg"},
    {"id":13,"title":"Вибухові кошенята","publisher":"Exploding Kittens","price":590.00,"coverUrl":"/covers/exploding-kittens.jpg"},
    {"id":4,"title":"Кодові імена","publisher":"Czech Games Edition","price":690.00,"coverUrl":"/covers/codenames.jpg"},
    {"id":24,"title":"Тільки одне","publisher":"Repos Production","price":790.00,"coverUrl":"/covers/just-one.jpg"},
    {"id":3,"title":"Діксіт","publisher":"Libellud","price":1290.00,"coverUrl":"/covers/dixit.jpg"}
  ],
  "page": 0,
  "size": 10,
  "totalElements": 6,
  "totalPages": 1
}
```

`totalElements` рахується вже за фільтром: 6 вечірніх ігор, а не всі 25.

### За кількістю гравців

`players=6` залишає ігри, де `minPlayers ≤ 6 ≤ maxPlayers`:

```bash
curl "http://localhost:8080/api/games/page?players=6"
```

Результат: `totalElements: 7` — Діксіт, Кодові імена, 7 чудес, Доббль, Містеріум, Уно, Тільки одне.

Обидва фільтри разом:

```bash
curl -G "http://localhost:8080/api/games/page" --data-urlencode "genre=Для двох" -d players=2
```

Результат: `totalElements: 2` — Печворк, Джайпур.

### Старий перелік без пагінації (як у 1.2)

`GET /api/games?genre=…` лишився для сумісності. Тепер він працює через похідний метод
`findByGenreIgnoreCaseOrderById`:

```bash
curl -G "http://localhost:8080/api/games" --data-urlencode "genre=Для двох"
```

## 4. Повнотекстовий пошук `/api/games/search?q=`

Міграція `004-fts-search-vector.yaml` додає до `board_games`:
- стовпець `search_vector tsvector`. Слова з назви мають вагу **A**, з жанру — **B**, з опису — **C**;
- **GIN-індекс** `idx_board_games_search_vector`;
- **тригер** `BEFORE INSERT OR UPDATE OF title, genre, description`, що перераховує вектор.

Запит — нативний SQL: `search_vector @@ plainto_tsquery('simple', :q)`, сортування за
`ts_rank(...) DESC, id`. Він повертає `id` ігор, а самі ігри разом із видавцями дочитує другий
запит (див. розділ 5, N+1).

### Пошук за одним словом, найрелевантніші першими

```bash
curl -G "http://localhost:8080/api/games/search" --data-urlencode "q=кооперативна"
```

```json
[
  {"id":25,"title":"Екіпаж","publisher":"KOSMOS","price":490.00,"coverUrl":"/covers/the-crew.jpg"},
  {"id":7,"title":"Пандемія","publisher":"Z-Man Games","price":1590.00,"coverUrl":"/covers/pandemic.jpg"},
  {"id":18,"title":"Ханабі","publisher":"Cocktail Games","price":390.00,"coverUrl":"/covers/hanabi.jpg"},
  {"id":19,"title":"Містеріум","publisher":"Libellud","price":1690.00,"coverUrl":"/covers/mysterium.jpg"},
  {"id":24,"title":"Тільки одне","publisher":"Repos Production","price":790.00,"coverUrl":"/covers/just-one.jpg"}
]
```

Чому саме такий порядок, видно з `ts_rank`:

```
 id |    title    |    genre     |  rank
----+-------------+--------------+--------
 25 | Екіпаж      | Кооперативна | 0.2736   ← слово і в жанрі (B), і в описі (C)
  7 | Пандемія    | Кооперативна | 0.2432   ← лише в жанрі (B)
 18 | Ханабі      | Кооперативна | 0.2432
 19 | Містеріум   | Кооперативна | 0.2432
 24 | Тільки одне | Вечірня      | 0.1216   ← лише в описі (C): «Кооперативна гра на слова»
```

### Кілька слів звужують результат (між словами «І»)

```bash
curl -G "http://localhost:8080/api/games/search" --data-urlencode "q=кооперативна гра"
```

```json
[
  {"id":25,"title":"Екіпаж","publisher":"KOSMOS","price":490.00,"coverUrl":"/covers/the-crew.jpg"},
  {"id":24,"title":"Тільки одне","publisher":"Repos Production","price":790.00,"coverUrl":"/covers/just-one.jpg"}
]
```

`plainto_tsquery('simple', 'Кооперативна гра!')` перетворює текст на `'кооперативна' & 'гра'`:
регістр зведено до нижнього, знак оклику відкинуто, між словами стоїть `&`.

Ще приклад: `q=гра на слова` дає 2 ігри, Кодові імена і Тільки одне.

### Шукає слова, а не підрядки

| Запит | Результат | Чому |
|---|---|---|
| `q=Каркасон` | Каркасон | ціле слово з назви |
| `q=Карк` | `[]` | це підрядок, а не слово (на відміну від `LIKE '%Карк%'`) |
| `q=тайли` | Каркасон | в описі є саме «тайли» |
| `q=тайлів` | Кінгдоміно, Каскадія | інша форма того самого слова — інші ігри |
| `q=стратегія` | 7 ігор жанру «Стратегія» | слово з жанру |
| `q=стратегії` | `[]` | конфігурація `'simple'` не має стемінгу: словоформи не зводяться до основи |
| `q=` з самих пробілів | `[]` | сервіс не звертається до БД |
| без `q` | `400 Bad Request` | параметр обов'язковий |

> Стемінг: для англійської є конфігурація `'english'`, яка зводить `games`/`game` до `game`.
> Вбудованої української конфігурації в PostgreSQL немає, тож `'simple'` — найбезпечніший вибір:
> пошук точний за словоформою.

### GIN-індекс справді використовується

На 25 рядках планувальник обирає повний перегляд таблиці, бо так дешевше. Щоб показати
індекс, заборонимо seq scan:

```bash
docker exec -it boardgames-2-6-postgres psql -U boardgames -d boardgames -c \
  "SET enable_seqscan = off; EXPLAIN SELECT id FROM board_games WHERE search_vector @@ plainto_tsquery('simple','кооперативна');"
```

```
 Bitmap Heap Scan on board_games  (cost=8.54..12.56 rows=1 width=8)
   Recheck Cond: (search_vector @@ '''кооперативна'''::tsquery)
   ->  Bitmap Index Scan on idx_board_games_search_vector  (cost=0.00..8.54 rows=1 width=0)
         Index Cond: (search_vector @@ '''кооперативна'''::tsquery)
```

Сам вектор гри, з позиціями слів і вагами:

```
SELECT search_vector FROM board_games WHERE id = 25;
 'взятки':6C 'виконайте':7C 'гра':4C 'екіпаж':1A 'екіпажу':10C 'кооперативна':2B,3C 'космічного':9C 'місії':8C 'на':5C
```

### Фільтр + пагінація (з 2.3) для порівняння

```bash
curl -G "http://localhost:8080/api/games/page" --data-urlencode "genre=Кооперативна" -d players=5 -d sort=price
```

Результат: `totalElements: 3` — Ханабі (390.00), Екіпаж (490.00), Містеріум (1690.00).

## 5. Проблема N+1 у логах SQL і як її прибрано

Міграція `005-publishers.yaml` винесла видавця в окрему таблицю `publishers`. У ній 20 видавців,
перенесених із колишньої текстової колонки. Гра посилається на видавця через `publisher_id`
(зовнішній ключ), а в коді це поле `@ManyToOne(fetch = LAZY) Publisher publisher`. API не змінився:
у JSON `publisher` і далі рядок із назвою.

Логи нижче — справжні. SQL-запити Hibernate видно, якщо запустити застосунок так:

```bash
java -jar target/boardgames-0.0.1-SNAPSHOT.jar --logging.level.org.hibernate.SQL=debug
# або: ./mvnw spring-boot:run -Dspring-boot.run.arguments=--logging.level.org.hibernate.SQL=debug
```

### До: `@EntityGraph` немає — 1 + 1 + 10 = 12 запитів на одну сторінку

```bash
curl "http://localhost:8080/api/games/page?page=0&size=10"
```

```
select bg1_0.id,bg1_0.cover_url,bg1_0.description,bg1_0.genre,bg1_0.max_players,bg1_0.min_age,bg1_0.min_players,bg1_0.play_time_minutes,bg1_0.price,bg1_0.publisher_id,bg1_0.title from board_games bg1_0 where (? is null or lower(bg1_0.genre)=lower(cast(? as varchar))) and (? is null or (bg1_0.min_players<=? and bg1_0.max_players>=?)) order by bg1_0.id fetch first ? rows only
select count(bg1_0.id) from board_games bg1_0 where (? is null or lower(bg1_0.genre)=lower(cast(? as varchar))) and (? is null or (bg1_0.min_players<=? and bg1_0.max_players>=?))
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.id=?
```

- **Перший запит** («1») читає лише `board_games`: замість видавця в ньому тільки `publisher_id`.
  Тому `publisher` у кожній грі — LAZY-проксі, у якого відомий лише id.
- Другий — `count` для `totalElements`. Він потрібен пагінації й до N+1 не належить.
- Далі **N = 10** однакових `SELECT … FROM publishers WHERE id=?`. Маппер кладе в картку
  `game.getPublisher().getName()`, і кожен проксі довантажується окремим запитом.
  На сторінці 0 всі 10 видавців різні. Якби двоє збігалися, запитів було б менше: вдруге
  Hibernate бере вже завантаженого видавця з persistence context.

Те саме було з пошуком (`SELECT * FROM board_games WHERE search_vector @@ …`, а потім 5 запитів до
`publishers` на 5 знайдених ігор) і з `GET /api/games/1` (2 запити замість одного).

### Після: `@EntityGraph(attributePaths = "publisher")` — 2 запити

```java
@EntityGraph(attributePaths = "publisher")
@Query(value = "SELECT g FROM BoardGame g LEFT JOIN g.publisher p WHERE …", countQuery = "…")
Page<BoardGame> findPage(String genre, Integer players, Pageable pageable);
```

`"publisher"` — назва **поля** `private Publisher publisher;` у класі `BoardGame`. Hibernate підтягує
видавця тим самим запитом через `LEFT JOIN`:

```
select bg1_0.id,bg1_0.cover_url,bg1_0.description,bg1_0.genre,bg1_0.max_players,bg1_0.min_age,bg1_0.min_players,bg1_0.play_time_minutes,bg1_0.price,p1_0.id,p1_0.name,bg1_0.title from board_games bg1_0 left join publishers p1_0 on p1_0.id=bg1_0.publisher_id where (? is null or lower(bg1_0.genre)=lower(cast(? as varchar))) and (? is null or (bg1_0.min_players<=? and bg1_0.max_players>=?)) order by bg1_0.id fetch first ? rows only
select count(bg1_0.id) from board_games bg1_0 where (? is null or lower(bg1_0.genre)=lower(cast(? as varchar))) and (? is null or (bg1_0.min_players<=? and bg1_0.max_players>=?))
```

Тепер у `select` є `p1_0.id, p1_0.name`, і жодного окремого запиту до `publishers` немає. `count` лишився
без JOIN. Відповідь та сама, що й до виправлення:

```json
["Hans im Glück","KOSMOS","Libellud","Czech Games Edition","Days of Wonder","Plan B Games","Z-Man Games","FryxGames","Stonemaier Games","Repos Production"]
```

| Запит | До | Після |
|---|---|---|
| `GET /api/games/page?size=10` | 12 (сторінка + count + 10 видавців) | **2** (сторінка з JOIN + count) |
| `GET /api/games/search?q=кооперативна` | 6 (пошук + 5 видавців) | **2** (FTS → id, потім ігри з JOIN) |
| `GET /api/games/1` | 2 | **1** |

**Пошук.** На нативний запит `@EntityGraph` не діє, тож пошук розбито на два кроки. Нативний FTS
повертає лише `id` у порядку `ts_rank`, а `findByIdIn(ids)` з `@EntityGraph` дочитує ігри з
видавцями (`… left join publishers … where bg1_0.id in (?,?,?,?,?)`). Порядок релевантності
відновлюється в Java. Виходить 2 запити за будь-якої кількості знайдених ігор.

Кількість запитів перевіряють і тести (`BoardGameJpaRepositoryDataJpaTest`, статистика Hibernate):
- успадкований `findAll(Pageable)` без графа дає `1 + 3` запити на 3 ігри різних видавців;
- `findPage` дає `1`;
- `findById` дає `1`;
- пошук дає `2`.

### Сортування за видавцем: `?sort=publisher`

У JSON `publisher` — назва, тож і сортувати треба за назвою. Сервіс перекладає `publisher` на
`publisher.name`:

```bash
curl "http://localhost:8080/api/games/page?size=5&sort=publisher&sort=id"
```

```
… from board_games bg1_0 left join publishers p1_0 on p1_0.id=bg1_0.publisher_id where … order by p1_0.name,bg1_0.id fetch first ? rows only
```

```json
[{"title":"Кінгдоміно","publisher":"Blue Orange"},{"title":"Ханабі","publisher":"Cocktail Games"},{"title":"Кодові імена","publisher":"Czech Games Edition"},{"title":"Квиток на потяг: Європа","publisher":"Days of Wonder"},{"title":"Дюна: Імперія","publisher":"Dire Wolf"}]
```

> Навіщо в JPQL `LEFT JOIN g.publisher p`, хоча `p` ніде не вжито. Без нього Spring Data дописує
> `ORDER BY g.publisher.name`, і Hibernate робить із цього неявний **INNER** JOIN. Тоді гра без видавця
> зникає зі сторінки: тест `findPage_sortsByPublisherName_keepingGamesWithoutPublisher` саме так і
> падав. З явним `LEFT JOIN` Hibernate використовує його і для сортування, і для `@EntityGraph`, тож у
> SQL один `left join`.

## 6. SQL-view `quick_games` (ігри до 30 хвилин)

View створює міграція `003`, а застосунок читає його нативним запитом.

```bash
curl "http://localhost:8080/api/games/quick"
```

```json
[
  {"id":13,"title":"Вибухові кошенята","genre":"Вечірня","playTimeMinutes":15,"price":590.00},
  {"id":12,"title":"Доббль","genre":"Вечірня","playTimeMinutes":15,"price":450.00},
  {"id":4,"title":"Кодові імена","genre":"Вечірня","playTimeMinutes":15,"price":690.00},
  {"id":15,"title":"Кінгдоміно","genre":"Сімейна","playTimeMinutes":15,"price":790.00},
  {"id":25,"title":"Екіпаж","genre":"Кооперативна","playTimeMinutes":20,"price":490.00},
  {"id":24,"title":"Тільки одне","genre":"Вечірня","playTimeMinutes":20,"price":790.00},
  {"id":18,"title":"Ханабі","genre":"Кооперативна","playTimeMinutes":25,"price":390.00},
  {"id":10,"title":"7 чудес","genre":"Стратегія","playTimeMinutes":30,"price":1790.00},
  {"id":17,"title":"Джайпур","genre":"Для двох","playTimeMinutes":30,"price":790.00},
  {"id":3,"title":"Діксіт","genre":"Вечірня","playTimeMinutes":30,"price":1290.00},
  {"id":16,"title":"Печворк","genre":"Для двох","playTimeMinutes":30,"price":890.00},
  {"id":11,"title":"Розкіш","genre":"Сімейна","playTimeMinutes":30,"price":1190.00},
  {"id":21,"title":"Уно","genre":"Вечірня","playTimeMinutes":30,"price":290.00}
]
```

## 7. Збережена функція `count_games_by_genre`

```bash
curl -G "http://localhost:8080/api/games/count" --data-urlencode "genre=Стратегія"
```

```json
{"genre":"Стратегія","count":7}
```

```bash
curl -G "http://localhost:8080/api/games/count" --data-urlencode "genre=кооперативна"
```

```json
{"genre":"кооперативна","count":4}
```

## 8. CRUD тепер працює з PostgreSQL

### Створити: 201, id = 26

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Кланк!",
    "publisher": "Dire Wolf",
    "genre": "Стратегія",
    "price": 1890.00,
    "minPlayers": 2,
    "maxPlayers": 4,
    "playTimeMinutes": 60,
    "minAge": 12,
    "coverUrl": "/covers/clank.jpg",
    "description": "Пробирайтесь у підземелля дракона по скарби й намагайтеся не шуміти."
  }'
```

```
HTTP/1.1 201
{"id":26,"title":"Кланк!","publisher":"Dire Wolf","genre":"Стратегія","price":1890.00,"minPlayers":2,"maxPlayers":4,"playTimeMinutes":60,"minAge":12,"coverUrl":"/covers/clank.jpg","description":"Пробирайтесь у підземелля дракона по скарби й намагайтеся не шуміти."}
```

`id = 26`, бо seed-міграція наприкінці виконує `ALTER TABLE board_games ALTER COLUMN id RESTART WITH 26`.
Без цього IDENTITY-лічильник почав би з 1, і вставка впала б на дублікаті ключа.

### Оновити: 200

```bash
curl -i -X PUT http://localhost:8080/api/games/26 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Кланк! У космосі",
    "publisher": "Renegade Game Studios",
    "genre": "Стратегія",
    "price": 1990.00,
    "minPlayers": 2,
    "maxPlayers": 4,
    "playTimeMinutes": 60,
    "minAge": 12,
    "coverUrl": "/covers/clank-in-space.jpg",
    "description": "Космічна версія: пробирайтесь на корабель лорда Еракса."
  }'
```

```
HTTP/1.1 200
{"id":26,"title":"Кланк! У космосі","publisher":"Renegade Game Studios","genre":"Стратегія","price":1990.00,"minPlayers":2,"maxPlayers":4,"playTimeMinutes":60,"minAge":12,"coverUrl":"/covers/clank-in-space.jpg","description":"Космічна версія: пробирайтесь на корабель лорда Еракса."}
```

`PUT /api/games/999` повертає `404`.

### Видавець: знайти за назвою або створити

У запиті `publisher` — рядок. Перед збереженням адаптер шукає видавця з такою назвою, а якщо його
немає — створює. Лог SQL:

```
-- POST, «Dire Wolf» уже є в publishers (видавець «Дюна: Імперія»):
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.name=?
insert into board_games (cover_url,description,genre,max_players,min_age,min_players,play_time_minutes,price,publisher_id,title) values (?,?,?,?,?,?,?,?,?,?)

-- PUT, «Renegade Game Studios» ще немає:
select bg1_0.id, … ,p1_0.id,p1_0.name,bg1_0.title from board_games bg1_0 left join publishers p1_0 on p1_0.id=bg1_0.publisher_id where bg1_0.id=?
select p1_0.id,p1_0.name from publishers p1_0 where p1_0.name=?
insert into publishers (name) values (?)
update board_games set cover_url=?,description=?,genre=?,max_players=?,min_age=?,min_players=?,play_time_minutes=?,price=?,publisher_id=?,title=? where id=?
```

```
boardgames=# SELECT g.id, g.title, p.id AS publisher_id, p.name AS publisher
             FROM board_games g LEFT JOIN publishers p ON p.id = g.publisher_id WHERE g.id IN (23, 26);
 id |      title       | publisher_id |       publisher
----+------------------+--------------+-----------------------
 23 | Дюна: Імперія    |            5 | Dire Wolf
 26 | Кланк! У космосі |           21 | Renegade Game Studios
```

Обидві «Dire Wolf»-гри посилаються на одного видавця, а «Renegade Game Studios» став 21-м.

### Видалити: 204, потім 404

```bash
curl -i -X DELETE http://localhost:8080/api/games/26   # 204
curl -i http://localhost:8080/api/games/26             # 404
curl -i -X DELETE http://localhost:8080/api/games/26   # 404
```

## 9. Дані в БД через `psql`

```bash
docker exec -it boardgames-2-6-postgres psql -U boardgames -d boardgames
```

```
boardgames=# \dt
                  List of relations
 Schema |         Name          | Type  |   Owner
--------+-----------------------+-------+------------
 public | board_games           | table | boardgames
 public | databasechangelog     | table | boardgames
 public | databasechangeloglock | table | boardgames
 public | publishers            | table | boardgames

boardgames=# \dv
            List of relations
 Schema |    Name     | Type |   Owner
--------+-------------+------+------------
 public | quick_games | view | boardgames

boardgames=# SELECT id, author, filename FROM databasechangelog ORDER BY orderexecuted;
                    id                    |   author   |                             filename
------------------------------------------+------------+-------------------------------------------------------------------
 001-create-board-games                   | boardgames | db/changelog/changes/001-create-board-games.yaml
 002-seed-board-games                     | boardgames | db/changelog/changes/002-seed-board-games.yaml
 003-create-quick-games-view              | boardgames | db/changelog/changes/003-quick-games-view-and-count-function.yaml
 003-create-count-games-by-genre-function | boardgames | db/changelog/changes/003-quick-games-view-and-count-function.yaml
 004-fts-search-vector                    | boardgames | db/changelog/changes/004-fts-search-vector.yaml
 005-publishers                           | boardgames | db/changelog/changes/005-publishers.yaml

boardgames=# SELECT count(*) FROM board_games;
 count
-------
    25

boardgames=# SELECT count(*) AS games, count(publisher_id) AS with_publisher FROM board_games;
 games | with_publisher
-------+----------------
    25 |             25

boardgames=# SELECT count(*) FROM publishers;
 count
-------
    20

boardgames=# SELECT g.id, g.title, p.name AS publisher
             FROM board_games g LEFT JOIN publishers p ON p.id = g.publisher_id ORDER BY g.id LIMIT 3;
 id |    title     |   publisher
----+--------------+---------------
  1 | Каркасон     | Hans im Glück
  2 | Колонізатори | KOSMOS
  3 | Діксіт       | Libellud

boardgames=# SELECT * FROM quick_games ORDER BY play_time_minutes, title LIMIT 3;
 id |       title       |  genre  | play_time_minutes | price
----+-------------------+---------+-------------------+--------
 13 | Вибухові кошенята | Вечірня |                15 | 590.00
 12 | Доббль            | Вечірня |                15 | 450.00
  4 | Кодові імена      | Вечірня |                15 | 690.00

boardgames=# SELECT count_games_by_genre('Вечірня');
 count_games_by_genre
----------------------
                    6
```

## 10. Дані переживають перезапуск

1. Створіть гру через `POST` (у прикладі вона отримала `id = 27`).
2. Зупиніть застосунок (Ctrl+C) і запустіть знову.
3. `curl http://localhost:8080/api/games/27` повертає ту саму гру:
   `{"id":27,"title":"Азул: Вітражі Синтри",...}`.

У лозі другого запуску Liquibase нічого не застосовує повторно: усі 6 changeSet'ів уже записані в
`DATABASECHANGELOG`.

```
Run:                          0
Previously run:               6
```

## 11. Той самий застосунок без БД (профіль `inmemory`)

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory
```

Docker не потрібен. Datasource, Liquibase і JPA вимкнено в `application-inmemory.yaml`, а
сховищем стає `InMemoryBoardGameRepository` з 5 стартовими іграми від `BoardGameSeeder`.
Сервіс і контролер ті самі:

```bash
curl "http://localhost:8080/api/games/page?size=2&sort=price,desc"
```

```json
{
  "content": [
    {"id":5,"title":"Квиток на потяг: Європа","publisher":"Days of Wonder","price":1990.00,"coverUrl":"/covers/ticket-to-ride-europe.jpg"},
    {"id":2,"title":"Колонізатори","publisher":"KOSMOS","price":1690.00,"coverUrl":"/covers/catan.jpg"}
  ],
  "page": 0,
  "size": 2,
  "totalElements": 5,
  "totalPages": 3
}
```


## 12. Відгуки до ігор у MongoDB (2.6)

Гра лежить у PostgreSQL, а відгуки до неї в MongoDB, у колекції `reviews`. Записи нижче зроблено
на 2.6 з чистими БД (Liquibase знову створив 25 ігор; гра 1 — «Каркасон», гра 2 — «Колонізатори»).

### Додати відгук: 201

```bash
curl -i -X POST http://localhost:8080/api/games/1/reviews -H "Content-Type: application/json" \
  -d '{"author":"Олена","rating":5,"text":"Грали втрьох, ідеально на вечір","playersCount":3,"tags":["з дітьми","швидка"]}'
```

```
HTTP/1.1 201
```
```json
{"id":"6b18fb8b72bc4c2c206bdae7","gameId":1,"author":"Олена","rating":5,"text":"Грали втрьох, ідеально на вечір","playersCount":3,"tags":["з дітьми","швидка"],"createdAt":"2026-12-09T06:56:11.554Z","replies":[]}
```

Поля `playersCount` і `tags` необов'язкові. Spring Data не пише `null` у документ, тож поля
`playersCount` у ньому просто не буде (у JSON відповіді воно `null`), а `tags` — порожній масив:

```bash
curl -X POST http://localhost:8080/api/games/1/reviews -H "Content-Type: application/json" \
  -d '{"author":"Іван","rating":4,"text":"Добра гра, але правила треба перечитати"}'
```
```json
{"id":"6b18fb8b72bc4c2c206bdae8","gameId":1,"author":"Іван","rating":4,"text":"Добра гра, але правила треба перечитати","playersCount":null,"tags":[],"createdAt":"2026-12-09T06:56:11.640Z","replies":[]}
```

І ще один відгук, до іншої гри:

```bash
curl -X POST http://localhost:8080/api/games/2/reviews -H "Content-Type: application/json" \
  -d '{"author":"Марія","rating":5,"text":"Найкраща кооперативна гра","tags":["кооперативна"]}'
```

### Перелік відгуків гри: найновіші першими

Похідний метод `findByGameIdOrderByCreatedAtDescIdDesc(1)`. Відгуку до гри 2 тут немає.

```bash
curl http://localhost:8080/api/games/1/reviews
```
```json
[{"id":"6b18fb8b72bc4c2c206bdae8","gameId":1,"author":"Іван","rating":4,"text":"Добра гра, але правила треба перечитати","playersCount":null,"tags":[],"createdAt":"2026-12-09T06:56:11.640Z","replies":[]},{"id":"6b18fb8b72bc4c2c206bdae7","gameId":1,"author":"Олена","rating":5,"text":"Грали втрьох, ідеально на вечір","playersCount":3,"tags":["з дітьми","швидка"],"createdAt":"2026-12-09T06:56:11.554Z","replies":[]}]
```

### Відгук до неіснуючої гри: 404, у Mongo нічого не пишеться

Між PostgreSQL і MongoDB немає зовнішнього ключа, тож сервіс спершу перевіряє гру в PostgreSQL.

```bash
curl -i -X POST http://localhost:8080/api/games/999/reviews -H "Content-Type: application/json" \
  -d '{"author":"Олена","rating":5,"text":"Гарна"}'
```
```
HTTP/1.1 404
```
```json
{"timestamp":"2026-12-09T06:56:18.794+00:00","status":404,"error":"Not Found","message":"Гру з id=999 не знайдено","path":"/api/games/999/reviews"}
```

Перелік для неіснуючої гри теж `404`:

```bash
curl -i http://localhost:8080/api/games/999/reviews     # HTTP/1.1 404, "Гру з id=999 не знайдено"
```

### Порожній текст: 400

```bash
curl -i -X POST http://localhost:8080/api/games/1/reviews -H "Content-Type: application/json" \
  -d '{"author":"Олена","rating":5,"text":""}'
```
```
HTTP/1.1 400
```
```json
{"timestamp":"2026-12-09T06:56:18.843+00:00","status":400,"error":"Bad Request","message":"Validation failed for object='reviewRequest'. Error count: 1","errors":[{"objectName":"reviewRequest","field":"text","rejectedValue":"","codes":["NotBlank.reviewRequest.text","NotBlank.text","NotBlank.java.lang.String","NotBlank"],"arguments":[{"codes":["reviewRequest.text","text"],"arguments":null,"defaultMessage":"text","code":"text"}],"defaultMessage":"текст відгуку обов'язковий","bindingFailure":false,"code":"NotBlank"}],"path":"/api/games/1/reviews"}
```

Оцінка поза 1–5 — так само `400`, із повідомленням `"оцінка має бути від 1 до 5"`:

```bash
curl -X POST http://localhost:8080/api/games/1/reviews -H "Content-Type: application/json" \
  -d '{"author":"Олена","rating":7,"text":"Гарна"}'
```

> Це стандартне тіло помилки Spring Boot; `errors` у ньому з'являється завдяки
> `server.error.include-binding-errors: always`. Єдиного `ErrorResponse` з 1.5 у цій гілці немає
> (модуль 2 починається з 1.2).

### Відповідь на відгук: вкладений документ

```bash
curl -i -X POST http://localhost:8080/api/reviews/6b18fb8b72bc4c2c206bdae7/replies -H "Content-Type: application/json" \
  -d '{"author":"Петро","text":"Згоден, утрьох найкраще"}'
```
```
HTTP/1.1 201
```
```json
{"id":"6b18fb8b72bc4c2c206bdae7","gameId":1,"author":"Олена","rating":5,"text":"Грали втрьох, ідеально на вечір","playersCount":3,"tags":["з дітьми","швидка"],"createdAt":"2026-12-09T06:56:11.554Z","replies":[{"author":"Петро","text":"Згоден, утрьох найкраще","createdAt":"2026-12-09T06:56:18.899Z"}]}
```

### Запит за вкладеним полем: відгуки, де відповідав Петро

Похідний метод `findByRepliesAuthor("Петро")`, тобто запит `{"replies.author": "Петро"}`.

```bash
curl -G http://localhost:8080/api/reviews --data-urlencode "replyAuthor=Петро"
```
```json
[{"id":"6b18fb8b72bc4c2c206bdae7","gameId":1,"author":"Олена","rating":5,"text":"Грали втрьох, ідеально на вечір","playersCount":3,"tags":["з дітьми","швидка"],"createdAt":"2026-12-09T06:56:11.554Z","replies":[{"author":"Петро","text":"Згоден, утрьох найкраще","createdAt":"2026-12-09T06:56:18.899Z"}]}]
```

### Як документ лежить у самій MongoDB

```bash
docker exec boardgames-2-6-mongo mongosh --quiet boardgames --eval 'db.reviews.find({_id: ObjectId("6b18fb8b72bc4c2c206bdae7")})'
```
```js
[
  {
    _id: ObjectId('6b18fb8b72bc4c2c206bdae7'),
    gameId: Long('1'),
    author: 'Олена',
    rating: 5,
    text: 'Грали втрьох, ідеально на вечір',
    playersCount: 3,
    tags: [ 'з дітьми', 'швидка' ],
    createdAt: ISODate('2026-12-09T06:56:11.554Z'),
    replies: [
      {
        author: 'Петро',
        text: 'Згоден, утрьох найкраще',
        createdAt: ISODate('2026-12-09T06:56:18.899Z')
      }
    ],
    _class: 'com.ua.boardgames.domain.Review'
  }
]
```

Відповідь лежить усередині відгуку, без окремої колекції. `_class` дописує Spring Data, щоб при
читанні знати, в який клас мапити документ.

Індекси: `_id` є завжди, а `gameId` створено з `@Indexed`. Вибірка відгуків гри йде через індекс
(`IXSCAN`). Запит за `replies.author` індексу не має й перебирає колекцію (`COLLSCAN`):

```bash
docker exec boardgames-2-6-mongo mongosh --quiet boardgames --eval 'db.reviews.getIndexes()'
```
```js
[
  { v: 2, key: { _id: 1 }, name: '_id_' },
  { v: 2, key: { gameId: 1 }, name: 'gameId' }
]
```
```bash
docker exec boardgames-2-6-mongo mongosh --quiet boardgames \
  --eval 'db.reviews.find({gameId: 1}).explain().queryPlanner.winningPlan.inputStage.stage'
# IXSCAN
docker exec boardgames-2-6-mongo mongosh --quiet boardgames \
  --eval 'db.reviews.find({"replies.author": "Петро"}).explain().queryPlanner.winningPlan.stage'
# COLLSCAN
```

### Видалити відгук: 204, потім 404

```bash
curl -i -X DELETE http://localhost:8080/api/reviews/6b18fb8b72bc4c2c206bdae8    # HTTP/1.1 204
curl -i -X DELETE http://localhost:8080/api/reviews/6b18fb8b72bc4c2c206bdae8    # HTTP/1.1 404
curl http://localhost:8080/api/games/1/reviews                                  # лишився лише відгук Олени
```

### Видалення гри прибирає її відгуки з MongoDB

Створюємо гру (id 26) і два відгуки до неї, потім видаляємо гру. Після коміту видалення в
PostgreSQL `ReviewCleanupListener` видаляє її відгуки з Mongo.

```bash
curl -X POST http://localhost:8080/api/games -H "Content-Type: application/json" \
  -d '{"title":"Тестова гра","publisher":"Ігромаг","genre":"Сімейна","price":500,"minPlayers":2,"maxPlayers":4,"playTimeMinutes":20,"minAge":6,"coverUrl":"/covers/test.jpg","description":"Для демонстрації"}'
# {"id":26, ...}
curl -X POST http://localhost:8080/api/games/26/reviews -H "Content-Type: application/json" -d '{"author":"Олена","rating":3,"text":"Перший"}'   # 201
curl -X POST http://localhost:8080/api/games/26/reviews -H "Content-Type: application/json" -d '{"author":"Іван","rating":2,"text":"Другий"}'     # 201

docker exec boardgames-2-6-mongo mongosh --quiet boardgames --eval 'db.reviews.countDocuments({gameId: 26})'
# 2
curl -i -X DELETE http://localhost:8080/api/games/26
# HTTP/1.1 204
docker exec boardgames-2-6-mongo mongosh --quiet boardgames --eval 'db.reviews.countDocuments({gameId: 26})'
# 0
docker exec boardgames-2-6-mongo mongosh --quiet boardgames --eval 'db.reviews.countDocuments()'
# 2     ← відгуки інших ігор (Олена до гри 1, Марія до гри 2) на місці
```

### Профіль `inmemory`: відгуків немає

Під профілем `inmemory` автоконфігурацію MongoDB вимкнено, а `ReviewController` позначено
`@Profile("!inmemory")`. Застосунок стартує без жодної БД, ігри працюють, відгуки ні:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory
curl -i http://localhost:8080/api/games/1/reviews      # HTTP/1.1 404 (такого ендпоінта немає)
```
