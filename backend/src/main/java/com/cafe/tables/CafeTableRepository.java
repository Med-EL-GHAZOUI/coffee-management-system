package com.cafe.tables;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CafeTableRepository extends JpaRepository<CafeTable, UUID> {
    List<CafeTable> findByArchivedFalseOrderByTableNumber();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from CafeTable t where t.id = :id and t.archived = false")
    Optional<CafeTable> lock(UUID id);
}
