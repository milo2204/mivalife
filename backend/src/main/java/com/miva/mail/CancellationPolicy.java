package com.miva.mail;

import java.util.List;

/**
 * MIVA LIFE's Cancellation & Rescheduling Policy, added at the bottom of every email the app sends.
 * Edit the wording here only: {@link #TEXT} and {@link #HTML} are both built from {@link #SECTIONS}.
 */
public final class CancellationPolicy {

    private CancellationPolicy() {
    }

    public static final String TITLE = "Cancellation & Rescheduling Policy";

    /** A heading (null = the intro) and its paragraphs; a list is a List of its points, "1." = numbered. */
    private record Section(String heading, List<Object> parts) {
    }

    private static final List<Section> SECTIONS = List.of(
            new Section(null, List.of(
                    "At MIVA Life, we want every client to get the most out of their classes. This policy explains how "
                            + "to reschedule a class you have paid for, and how cancellations are handled.",
                    "It applies to all classes booked and paid for through MIVA Life.")),
            new Section("Rescheduling Window", List.of(
                    "You may change your scheduled class(es) within 30 days from the date of payment.",
                    List.of(
                            "Advance changes: Reschedule any time within the 30-day window.",
                            "Same-day changes: If you need to change a class on the day it takes place, you must "
                                    + "reschedule at least one (1) hour before the class start time.",
                            "Requests made less than one hour before class, or after the 30-day window has passed, "
                                    + "cannot be rescheduled."))),
            new Section("How to Reschedule Online", List.of(
                    "The quickest way to change your class is through our website:",
                    List.of(
                            "1. Go to the Classes section of the MIVA Life website.",
                            "2. Enter the email address you used when you registered.",
                            "3. Click \"Reschedule Class\" and choose your new class date and time."))),
            new Section("Need Help Rescheduling?", List.of(
                    "If for any reason you are unable to change your class through the website, our team is happy to "
                            + "help. Reach out to us by:",
                    List.of(
                            "Submitting the contact form on our website, or",
                            "Sending us a message directly through our social media channels."),
                    "Please include your name, registered email, and the class you want to change. To meet the "
                            + "deadlines above, contact us at least one hour before your scheduled class.")),
            new Section("Cancellations and Refunds", List.of(
                    "All class payments are non-refundable. No refunds will be issued if you decide to cancel a "
                            + "scheduled class. We encourage you to use the rescheduling options above so you can "
                            + "still enjoy the class you paid for.")),
            new Section("Acknowledgment", List.of(
                    "By booking and paying for a class with MIVA Life, you confirm that you have read, understood, and "
                            + "agreed to this Cancellation & Rescheduling Policy. MIVA Life may update this policy from "
                            + "time to time; the version posted on our website applies.",
                    "Thank you for being part of the MIVA LIFE family — we look forward to seeing you in class!")));

    /** For plain-text emails: a separator line, then the policy. */
    public static final String TEXT = text();

    /** For HTML emails: the policy in smaller, gray text under a line. */
    public static final String HTML = html();

    private static String text() {
        StringBuilder out = new StringBuilder("\n").append("-".repeat(60)).append("\n")
                .append(TITLE.toUpperCase()).append("\n\n");
        for (Section section : SECTIONS) {
            if (section.heading() != null) {
                out.append(section.heading()).append("\n");
            }
            for (Object part : section.parts()) {
                if (part instanceof List<?> points) {
                    points.forEach(p -> out.append(numbered(p) ? "  " : "  * ").append(p).append("\n"));
                } else {
                    out.append(part).append("\n");
                }
            }
            out.append("\n");
        }
        return out.toString();
    }

    private static String html() {
        // MIVA LIFE colours (EmailLayout): olive line and headings, gray small text
        StringBuilder out = new StringBuilder("<div style=\"margin-top: 28px; padding-top: 16px; "
                + "border-top: 2px solid #78831e; font-size: 12px; line-height: 1.5; color: #6b6b6b;\">")
                .append("<p style=\"margin: 0 0 8px; font-family: 'Fraunces', Georgia, serif; font-size: 15px; "
                        + "color: #252a16;\"><strong>").append(escape(TITLE)).append("</strong></p>");
        for (Section section : SECTIONS) {
            if (section.heading() != null) {
                out.append("<p style=\"margin: 12px 0 4px; color: #252a16;\"><strong>")
                        .append(escape(section.heading())).append("</strong></p>");
            }
            for (Object part : section.parts()) {
                if (part instanceof List<?> points) {
                    boolean numbered = !points.isEmpty() && numbered(points.getFirst());
                    out.append(numbered ? "<ol" : "<ul").append(" style=\"margin: 4px 0; padding-left: 20px;\">");
                    // A numbered point drops its "1. ": the list numbers it
                    points.forEach(p -> out.append("<li>")
                            .append(escape(numbered ? p.toString().replaceFirst("^\\d+\\.\\s*", "") : p.toString()))
                            .append("</li>"));
                    out.append(numbered ? "</ol>" : "</ul>");
                } else {
                    out.append("<p style=\"margin: 4px 0;\">").append(escape(part.toString())).append("</p>");
                }
            }
        }
        return out.append("</div>").toString();
    }

    private static boolean numbered(Object point) {
        return point.toString().matches("^\\d+\\..*");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
