package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassCategoryRepository extends JpaRepository<ClassCategory, Long> {

    Optional<ClassCategory> findBySlug(String slug);

    List<ClassCategory> findAllByOrderBySortOrderAsc();
}
