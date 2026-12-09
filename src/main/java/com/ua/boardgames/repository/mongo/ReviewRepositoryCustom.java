package com.ua.boardgames.repository.mongo;

import com.ua.boardgames.domain.Reply;

/**
 * Власні операції над відгуками, яких немає в {@code MongoRepository}. Spring Data зшиває цей
 * інтерфейс із {@link ReviewRepository}: реалізація шукається за іменем {@code ...Impl}.
 */
public interface ReviewRepositoryCustom {

    /**
     * Дописує відповідь у кінець масиву {@code replies} ОДНІЄЮ атомарною операцією
     * ({@code $push}). Варіант «прочитати відгук, додати в список, зберегти» губив би відповіді,
     * якщо двоє відповідають одночасно: обидва прочитали б старий масив, і другий запис
     * затер би перший.
     *
     * @return true, якщо відгук із таким id існує (і відповідь додано)
     */
    boolean pushReply(String reviewId, Reply reply);
}
