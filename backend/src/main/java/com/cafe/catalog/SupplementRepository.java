package com.cafe.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SupplementRepository extends JpaRepository<Supplement, UUID> {
}
