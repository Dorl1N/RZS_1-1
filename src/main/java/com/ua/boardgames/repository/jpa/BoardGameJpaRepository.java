package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.BoardGame;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA репозиторій для {@link BoardGame}.
 *
 * ШАР: repository/jpa. Реалізацію інтерфейсу генерує Spring Data: від {@link JpaRepository}
 * успадковано findAll, findById, save, existsById, deleteById, deleteAll тощо.
 *
 * Це НЕ доменний контракт {@code BoardGameRepository} — з ним цей інтерфейс поєднує
 * адаптер {@link JpaBoardGameRepositoryAdapter}.
 */
public interface BoardGameJpaRepository extends JpaRepository<BoardGame, Long> {

    /**
     * Похідний запит (derived query): Spring Data будує SQL з назви методу —
     * WHERE UPPER(genre) = UPPER(?) ORDER BY id.
     */
    List<BoardGame> findByGenreIgnoreCaseOrderById(String genre);
}
