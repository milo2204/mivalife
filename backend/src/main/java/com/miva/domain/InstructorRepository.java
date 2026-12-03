package com.miva.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InstructorRepository extends JpaRepository<Instructor, Long> {

    List<Instructor> findByActiveTrueOrderByFirstNameAsc();
}
