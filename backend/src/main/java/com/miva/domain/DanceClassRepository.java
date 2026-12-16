package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DanceClassRepository extends JpaRepository<DanceClassEntity, Long> {

    /** Classes shown on the website, in display order */
    List<DanceClassEntity> findByActiveTrueOrderBySortOrderAsc();

    Optional<DanceClassEntity> findBySlugAndActiveTrue(String slug);

    /** Hidden classes too */
    Optional<DanceClassEntity> findBySlug(String slug);

    /** Every class, hidden ones too (admin page), in display order */
    List<DanceClassEntity> findAllByOrderBySortOrderAscIdAsc();

    boolean existsBySlug(String slug);

    /** The classes in a category, hidden ones too, in display order */
    List<DanceClassEntity> findByCategoryIdOrderBySortOrderAscIdAsc(Long categoryId);

    /**
     * Deletes the class row (its bookings, sessions and weekly times must be deleted first). Clears the
     * persistence context afterwards, so no loaded entity still points at the deleted rows.
     */
    @Modifying(clearAutomatically = true)
    @Query(value = "DELETE FROM dance_class WHERE id = :id", nativeQuery = true)
    int deleteRow(@Param("id") Long id);

    @Query("SELECT COALESCE(MAX(c.sortOrder), 0) FROM DanceClassEntity c")
    int maxSortOrder();
}
