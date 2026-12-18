package com.miva.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** The home page's announcement slides. */
public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    /** Carousel order: lowest sort_order first, then oldest first. */
    List<Announcement> findAllByOrderBySortOrderAscIdAsc();

    @Query("SELECT COALESCE(MAX(a.sortOrder), 0) FROM Announcement a")
    int maxSortOrder();
}
