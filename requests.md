# Приклади запитів — Заняття 1.2 (повний CRUD)

Бек має бути запущений: `./mvnw spring-boot:run` (порт 8080).

Усі операції: перелік, фільтр за жанром, одна гра, створення, оновлення, видалення.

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
  -d '{ "title": "X", "publisher": "Y", "genre": "Z", "price": 1 }'
```

Очікувано: `HTTP/1.1 404`, тіло:
```json
{ "timestamp": "...", "status": 404, "error": "Not Found", "path": "/api/games/999" }
```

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
