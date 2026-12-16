package com.miva.domain;

import org.springframework.data.jpa.repository.JpaRepository;

/** Class photos, keyed by the class's id. */
public interface ClassImageRepository extends JpaRepository<ClassImage, Long> {
}
