package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DanceClassRepository extends JpaRepository<DanceClassEntity, Long> {

    /** Classes shown on the website, in display order */
    List<DanceClassEntity> findByActiveTrueOrderBySortOrderAsc();

    Optional<DanceClassEntity> findBySlugAndActiveTrue(String slug);
}
