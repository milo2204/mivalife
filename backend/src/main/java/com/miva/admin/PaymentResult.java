package com.miva.admin;

/**
 * Answer of POST /api/admin/students/{id}/payment. Mirrored by PaymentResult in frontend/src/admin/adminTypes.ts.
 *
 * @param student the student's row with the new payment status
 * @param emailed whether an email is on its way to the student (false when back to not checked, or no mail server is set)
 */
public record PaymentResult(RegisteredStudent student, boolean emailed) {
}
