package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByEmailIgnoreCase(String email);

    /** Students whose "first last" name is exactly this one, ignoring case (several people can share a name). */
    @Query("SELECT s FROM Student s WHERE lower(concat(s.firstName, ' ', s.lastName)) = lower(:fullName)")
    List<Student> findByFullName(String fullName);
}
