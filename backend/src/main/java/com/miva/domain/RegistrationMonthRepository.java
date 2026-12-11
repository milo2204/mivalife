package com.miva.domain;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** Ids are the first day of the month, e.g. 2027-01-01. */
public interface RegistrationMonthRepository extends JpaRepository<RegistrationMonth, LocalDate> {

    /** Open months from the given one on, soonest first */
    List<RegistrationMonth> findByMonthGreaterThanEqualOrderByMonthAsc(LocalDate from);
}
