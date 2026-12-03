# Приклади запитів — Заняття 1.3 (CRUD власної сутності + валідація)

Бек має бути запущений: `./mvnw spring-boot:run` (порт 8080).

Усі операції: перелік, фільтр за жанром, одна гра, створення, оновлення, видалення.
Наприкінці (розділ 9) — запити, що порушують валідацію вхідного DTO.

> Дані зберігаються в пам'яті: після перезапуску застосунку повертаються 5 стартових
> ігор із `BoardGameSeeder`. Відповіді нижче отримано, коли запити виконували по черзі
> одразу після запуску.

---

## 1. Перелік ігор

```bash
curl http://localhost:8080/api/games
```

Очікувана відповідь:
```json
[
  { "id": 1, "title": "Каркасон", "publisher": "Hans im Glück", "price": 1150.00, "coverUrl": "/covers/carcassonne.jpg" },
  { "id": 2, "title": "Колонізатори", "publisher": "KOSMOS", "price": 1690.00, "coverUrl": "/covers/catan.jpg" },
  { "id": 3, "title": "Діксіт", "publisher": "Libellud", "price": 1290.00, "coverUrl": "/covers/dixit.jpg" },
  { "id": 4, "title": "Кодові імена", "publisher": "Czech Games Edition", "price": 690.00, "coverUrl": "/covers/codenames.jpg" },
  { "id": 5, "title": "Квиток на потяг: Європа", "publisher": "Days of Wonder", "price": 1990.00, "coverUrl": "/covers/ticket-to-ride-europe.jpg" }
]
```

## 2. Перелік із фільтром за жанром

Жанри в стартових даних: `Сімейна`, `Стратегія`, `Вечірня`. Регістр не важливий.

```bash
curl -G http://localhost:8080/api/games --data-urlencode "genre=Вечірня"
```

Очікувана відповідь (лише ігри цього жанру):
```json
[
  { "id": 3, "title": "Діксіт", "publisher": "Libellud", "price": 1290.00, "coverUrl": "/covers/dixit.jpg" },
  { "id": 4, "title": "Кодові імена", "publisher": "Czech Games Edition", "price": 690.00, "coverUrl": "/covers/codenames.jpg" }
]
```

> **Чому `--data-urlencode`?** Кирилицю в URL треба кодувати. Якщо написати
> `curl "http://localhost:8080/api/games?genre=Вечірня"`, curl відправить «сирі» байти
> UTF-8, і вбудований Tomcat відповість `400 Bad Request`. Браузер кодує адресу сам,
> тому там можна писати просто `?genre=Вечірня`. Еквівалент у закодованому вигляді:
> `curl "http://localhost:8080/api/games?genre=%D0%92%D0%B5%D1%87%D1%96%D1%80%D0%BD%D1%8F"`.

## 3. Одна гра з деталями

```bash
curl http://localhost:8080/api/games/1
```

Очікувана відповідь:
```json
{
  "id": 1,
  "title": "Каркасон",
  "publisher": "Hans im Glück",
  "genre": "Сімейна",
  "price": 1150.00,
  "minPlayers": 2,
  "maxPlayers": 5,
  "playTimeMinutes": 35,
  "minAge": 7,
  "coverUrl": "/covers/carcassonne.jpg",
  "description": "Гравці по черзі викладають тайли й будують середньовічні міста, дороги та монастирі."
}
```

Неіснуючий id:

```bash
curl -i http://localhost:8080/api/games/999
```

Очікувано: `HTTP/1.1 404`, тіло:
```json
{ "timestamp": "...", "status": 404, "error": "Not Found", "path": "/api/games/999" }
```

## 4. Створити гру (POST → 201 Created)

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Азул",
    "publisher": "Plan B Games",
    "genre": "Сімейна",
    "price": 1450.00,
    "minPlayers": 2,
    "maxPlayers": 4,
    "playTimeMinutes": 45,
    "minAge": 8,
    "coverUrl": "/covers/azul.jpg",
    "description": "Викладайте візерунки з кольорової плитки, щоб прикрасити стіни королівського палацу."
  }'
```

Очікувано: `HTTP/1.1 201` і створена гра з призначеним `id`:
```json
{
  "id": 6,
  "title": "Азул",
  "publisher": "Plan B Games",
  "genre": "Сімейна",
  "price": 1450.00,
  "minPlayers": 2,
  "maxPlayers": 4,
  "playTimeMinutes": 45,
  "minAge": 8,
  "coverUrl": "/covers/azul.jpg",
  "description": "Викладайте візерунки з кольорової плитки, щоб прикрасити стіни королівського палацу."
}
```

## 5. Оновити гру (PUT → 200 OK)

```bash
curl -i -X PUT http://localhost:8080/api/games/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Каркасон: Нове видання",
    "publisher": "Hans im Glück",
    "genre": "Сімейна",
    "price": 1250.00,
    "minPlayers": 2,
    "maxPlayers": 5,
    "playTimeMinutes": 45,
    "minAge": 7,
    "coverUrl": "/covers/carcassonne.jpg",
    "description": "Оновлене видання класичної гри з тайлами."
  }'
```

Очікувано: `HTTP/1.1 200` і оновлена гра:
```json
{
  "id": 1,
  "title": "Каркасон: Нове видання",
  "publisher": "Hans im Glück",
  "genre": "Сімейна",
  "price": 1250.00,
  "minPlayers": 2,
  "maxPlayers": 5,
  "playTimeMinutes": 45,
  "minAge": 7,
  "coverUrl": "/covers/carcassonne.jpg",
  "description": "Оновлене видання класичної гри з тайлами."
}
```

## 6. Оновити неіснуючу гру → 404

```bash
curl -i -X PUT http://localhost:8080/api/games/999 \
  -H "Content-Type: application/json" \
  -d '{ "title": "Азул", "publisher": "Plan B Games", "genre": "Сімейна", "price": 1450.00,
        "minPlayers": 2, "maxPlayers": 4 }'
```

Очікувано: `HTTP/1.1 404`, тіло:
```json
{ "timestamp": "...", "status": 404, "error": "Not Found", "path": "/api/games/999" }
```

> Тіло має бути валідним (див. розділ 9). Інакше відповідь буде `400`, а не `404`: валідація
> спрацьовує ще до виклику сервісу, тож до пошуку гри за id справа не доходить.

## 7. Видалити гру (DELETE → 204 No Content)

```bash
curl -i -X DELETE http://localhost:8080/api/games/2
```

Очікувано: `HTTP/1.1 204` без тіла. Після цього `curl -i http://localhost:8080/api/games/2`
повертає `404`.

## 8. Видалити неіснуючу гру → 404

```bash
curl -i -X DELETE http://localhost:8080/api/games/999
```

Очікувано: `HTTP/1.1 404`.

---

## Перелік після кроків 4–7

```bash
curl http://localhost:8080/api/games
```

```json
[
  { "id": 1, "title": "Каркасон: Нове видання", "publisher": "Hans im Glück", "price": 1250.00, "coverUrl": "/covers/carcassonne.jpg" },
  { "id": 3, "title": "Діксіт", "publisher": "Libellud", "price": 1290.00, "coverUrl": "/covers/dixit.jpg" },
  { "id": 4, "title": "Кодові імена", "publisher": "Czech Games Edition", "price": 690.00, "coverUrl": "/covers/codenames.jpg" },
  { "id": 5, "title": "Квиток на потяг: Європа", "publisher": "Days of Wonder", "price": 1990.00, "coverUrl": "/covers/ticket-to-ride-europe.jpg" },
  { "id": 6, "title": "Азул", "publisher": "Plan B Games", "price": 1450.00, "coverUrl": "/covers/azul.jpg" }
]
```

---

## 9. Валідація вхідного DTO → 400 Bad Request

Правила записано анотаціями в `BoardGameRequest`:

| Поле | Правило |
|---|---|
| `title`, `publisher`, `genre` | `@NotBlank` — не порожні й не з самих пробілів |
| `price` | `@NotNull` + `@Positive` |
| `minPlayers`, `maxPlayers` | `@NotNull` + `@Positive` |
| `playTimeMinutes` | `@Positive` (необов'язкове) |
| `minAge` | `@PositiveOrZero` (необов'язкове) |
| `maxPlayers` ≥ `minPlayers` | `@AssertTrue` на методі `isPlayersRangeValid()` |

Перевірку вмикає `@Valid` перед `@RequestBody` у контролері. Якщо правило порушено, Spring
відповідає `400` і **сервіс не викликається**: гра не створюється й не змінюється.
Завдяки `server.error.include-binding-errors: always` у тілі відповіді є масив `errors` із
переліком порушених полів. Порядок елементів у ньому не фіксований.

### Порожня назва й від'ємна ціна

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "publisher": "Plan B Games", "genre": "Сімейна", "price": -10,
        "minPlayers": 2, "maxPlayers": 4 }'
```

Відповідь: `HTTP/1.1 400`. Тіло скорочено: у кожному елементі `errors` є ще службові поля
`codes`, `arguments`, `objectName`, `bindingFailure`, `code`.
```json
{
  "status": 400,
  "error": "Bad Request",
  "errors": [
    { "field": "price", "rejectedValue": -10, "defaultMessage": "ціна має бути більшою за 0" },
    { "field": "title", "rejectedValue": "",  "defaultMessage": "назва обов'язкова" }
  ],
  "path": "/api/games"
}
```

### Не задано обов'язкові поля

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "Азул" }'
```

`HTTP/1.1 400`, у `errors` 5 полів:
```
minPlayers  → мінімальна кількість гравців обов'язкова
maxPlayers  → максимальна кількість гравців обов'язкова
publisher   → видавець обов'язковий
price       → ціна обов'язкова
genre       → жанр обов'язковий
```

### Максимум гравців менший за мінімум (правило між полями)

```bash
curl -i -X POST http://localhost:8080/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "Азул", "publisher": "Plan B Games", "genre": "Сімейна", "price": 1450.00,
        "minPlayers": 4, "maxPlayers": 2 }'
```

`HTTP/1.1 400`:
```
playersRangeValid → maxPlayers має бути не меншим за minPlayers
```

### Невалідне оновлення

```bash
curl -i -X PUT http://localhost:8080/api/games/1 \
  -H "Content-Type: application/json" \
  -d '{ "title": "Каркасон", "publisher": "Hans im Glück", "genre": "Сімейна", "price": 0,
        "minPlayers": 2, "maxPlayers": 5 }'
```

`HTTP/1.1 400` (`price` → «ціна має бути більшою за 0»). Гра з id=1 лишається без змін.
