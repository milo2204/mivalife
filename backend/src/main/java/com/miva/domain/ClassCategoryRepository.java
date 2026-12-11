package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassCategoryRepository extends JpaRepository<ClassCategory, Long> {

    Optional<ClassCategory> findBySlug(String slug);

    List<ClassCategory> findAllByOrderBySortOrderAsc();

    /** Every category in display order; ties by id (admin page) */
    List<ClassCategory> findAllByOrderBySortOrderAscIdAsc();

    boolean existsBySlug(String slug);

    @Query("SELECT COALESCE(MAX(c.sortOrder), 0) FROM ClassCategory c")
    int maxSortOrder();
}
