package com.ua.boardgames.repository.mongo;

import com.ua.boardgames.domain.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Репозиторій відгуків у MongoDB. {@link MongoRepository} дає готовий CRUD
 * (save, findById, findAll, deleteById, deleteAll…); реалізацію генерує Spring Data MongoDB.
 * Тип ключа String, бо _id документа рядок.
 *
 * Похідні методи: запит будується з назви методу, без жодного рядка запиту.
 *
 * Під профілем inmemory автоконфігурацію Mongo вимкнено, тому репозиторій там не створюється.
 */
public interface ReviewRepository extends MongoRepository<Review, String>, ReviewRepositoryCustom {

    /**
     * Відгуки однієї гри, найновіші першими. Друге сортування за id розриває нічию: createdAt
     * у Mongo має точність до мілісекунди, а ObjectId, створені однією JVM, зростають.
     */
    List<Review> findByGameIdOrderByCreatedAtDescIdDesc(Long gameId);

    /** Запит за ВКЛАДЕНИМ полем: відгуки, під якими є відповідь цього автора (replies.author). */
    List<Review> findByRepliesAuthor(String author);

    /** Видалити всі відгуки гри; повертає кількість видалених. */
    long deleteByGameId(Long gameId);
}
