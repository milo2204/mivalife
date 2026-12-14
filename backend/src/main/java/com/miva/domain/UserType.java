package com.miva.domain;

/**
 * Who a sign-in account belongs to (column users.user_type). Separate from the role, which decides what
 * the account may do.
 */
public enum UserType {
    /** Works at the studio; no student or instructor record */
    STAFF,
    /** Teaches; linked to an instructor record */
    INSTRUCTOR,
    /** Takes classes; linked to the student record with the same email */
    STUDENT
}
