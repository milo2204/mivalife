package com.miva.domain;

import org.springframework.data.jpa.repository.JpaRepository;

/** Announcement slide images, keyed by the slide's id. */
public interface AnnouncementImageRepository extends JpaRepository<AnnouncementImage, Long> {
}
