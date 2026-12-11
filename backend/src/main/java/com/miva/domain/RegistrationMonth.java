package com.miva.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A month an admin opened for student registration. Table: registration_month */
@Entity
@Table(name = "registration_month")
public class RegistrationMonth {

    /** First day of the month */
    @Id
    private LocalDate month;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt = Instant.now();

    /** Null when opened by a migration */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opened_by")
    private AppUser openedBy;

    protected RegistrationMonth() {
    }

    public RegistrationMonth(YearMonth month, AppUser openedBy) {
        this.month = month.atDay(1);
        this.openedBy = openedBy;
    }

    public YearMonth getYearMonth() { return YearMonth.from(month); }
    public LocalDate getMonth() { return month; }
    public Instant getOpenedAt() { return openedAt; }
    public AppUser getOpenedBy() { return openedBy; }
}
