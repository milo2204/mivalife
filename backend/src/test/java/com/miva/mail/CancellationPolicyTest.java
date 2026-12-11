package com.miva.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CancellationPolicyTest {

    @Test
    void plainTextHasEverySectionAndPoint() {
        assertThat(CancellationPolicy.TEXT).contains(
                "CANCELLATION & RESCHEDULING POLICY",
                "It applies to all classes booked and paid for through MIVA Life.",
                "Rescheduling Window\nYou may change your scheduled class(es) within 30 days from the date of payment.",
                "  * Advance changes: Reschedule any time within the 30-day window.",
                "  1. Go to the Classes section of the MIVA Life website.",
                "  3. Click \"Reschedule Class\" and choose your new class date and time.",
                "Need Help Rescheduling?",
                "All class payments are non-refundable.",
                "Acknowledgment",
                "Thank you for being part of the MIVA LIFE family — we look forward to seeing you in class!");
    }

    @Test
    void htmlUsesListsAndEscapesText() {
        assertThat(CancellationPolicy.HTML)
                .contains("<strong>Cancellation &amp; Rescheduling Policy</strong>",
                        "<li>Go to the Classes section of the MIVA Life website.</li>",
                        "<li>Click &quot;Reschedule Class&quot; and choose your new class date and time.</li>",
                        "<li>Sending us a message directly through our social media channels.</li>")
                .contains("<ol", "<ul")
                .doesNotContain("<li>1.");
    }
}
