package com.miva.privacy;

/**
 * Hides most of a student's or visitor's email address in the logs (GDPR data minimisation): enough
 * to tell two people apart when reading the log, not enough to contact them. Use the record's id
 * (student #12, inquiry #7) to find the person in the database. Staff emails in admin activity lines
 * stay whole, so it's clear who did what.
 */
public final class Masked {

    private Masked() {
    }

    /** "ana.lopez@example.com" → "a***@example.com"; anything without an @ → "***". */
    public static String email(String email) {
        if (email == null) {
            return "***";
        }
        String value = email.strip();
        int at = value.lastIndexOf('@');
        if (at <= 0 || at == value.length() - 1) {
            return "***";
        }
        return value.charAt(0) + "***" + value.substring(at);
    }
}
