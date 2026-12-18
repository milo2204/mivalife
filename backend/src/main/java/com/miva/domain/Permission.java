package com.miva.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Something a signed-in user may do, e.g. "classes.manage". Table: permission */
@Entity
@Table(name = "permission")
public class Permission {

    public static final String CLASSES_MANAGE = "classes.manage";
    public static final String SCHEDULES_MANAGE = "schedules.manage";
    public static final String REGISTRATION_MONTHS_MANAGE = "registration_months.manage";
    /** Users page: add, edit and remove users; create roles */
    public static final String USERS_MANAGE = "users.manage";
    /** Privacy page: download or erase everything stored about a person (GDPR) */
    public static final String PRIVACY_MANAGE = "privacy.manage";
    /** Announcements page: the home page's carousel slides */
    public static final String ANNOUNCEMENTS_MANAGE = "announcements.manage";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(nullable = false, length = 200)
    private String description;

    protected Permission() {
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getDescription() { return description; }
}
