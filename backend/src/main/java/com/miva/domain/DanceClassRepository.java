package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DanceClassRepository extends JpaRepository<DanceClassEntity, Long> {

    /** Classes shown on the website, in display order */
    List<DanceClassEntity> findByActiveTrueOrderBySortOrderAsc();

    Optional<DanceClassEntity> findBySlugAndActiveTrue(String slug);

    /** Every class, hidden ones too (admin page), in display order */
    List<DanceClassEntity> findAllByOrderBySortOrderAscIdAsc();

    boolean existsBySlug(String slug);

    @Query("SELECT COALESCE(MAX(c.sortOrder), 0) FROM DanceClassEntity c")
    int maxSortOrder();
}
