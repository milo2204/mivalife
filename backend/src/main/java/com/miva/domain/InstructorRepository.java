package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InstructorRepository extends JpaRepository<Instructor, Long> {

    List<Instructor> findByActiveTrueOrderByFirstNameAsc();

    List<Instructor> findAllByOrderByFirstNameAscLastNameAsc();

    Optional<Instructor> findByEmailIgnoreCase(String email);
}
