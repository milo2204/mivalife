package com.miva.admin;

/**
 * What deleting a class takes with it, shown before the admin confirms and returned once it's done.
 *
 * @param registrations bookings of any date of the class, cancelled ones not counted
 * @param paid          of those, how many were marked Paid
 */
public record ClassUsage(long id, String name, long registrations, long paid) {
}
