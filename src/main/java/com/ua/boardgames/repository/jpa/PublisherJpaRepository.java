package com.ua.boardgames.repository.jpa;

import com.ua.boardgames.domain.Publisher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Spring Data репозиторій видавців: потрібен адаптеру, щоб знайти видавця за назвою. */
public interface PublisherJpaRepository extends JpaRepository<Publisher, Long> {

    /** Derived query: WHERE name = ? (назва унікальна — uq_publishers_name). */
    Optional<Publisher> findByName(String name);
}
