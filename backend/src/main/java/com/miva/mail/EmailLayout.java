package com.miva.mail;

import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.MimeMessageHelper;

import jakarta.mail.MessagingException;

/**
 * The MIVA LIFE look for every HTML email: the website's colours (frontend/src/index.css), a dark
 * olive header with the MIVA LIFE logo image in beige (see addLogo), an olive accent line, the message on a white card over beige, and the
 * Cancellation & Rescheduling Policy at the bottom.
 *
 * Mail apps ignore most CSS, so everything is inline styles and tables; fonts fall back to ones every
 * device has (Fraunces → Georgia, Inter → Arial). Each email still has a plain-text version too.
 * Text from visitors (names, messages) must go through {@link #escape} or {@link #text}.
 */
public final class EmailLayout {

    private EmailLayout() {
    }

    // The website's palette (frontend/src/index.css)
    public static final String OLIVE_DARK = "#252a16";
    public static final String OLIVE = "#78831e";
    public static final String BEIGE = "#f6f1e8";
    public static final String BLACK = "#1a1a1a";
    public static final String GRAY = "#6b6b6b";
    public static final String RED = "#b3261e";

    private static final String SERIF = "'Fraunces', Georgia, 'Times New Roman', serif";
    private static final String SANS = "'Inter', Arial, Helvetica, sans-serif";

    /** The Content-ID of the logo in the header: the page's img points to cid:miva-logo. */
    public static final String LOGO_ID = "miva-logo";
    /**
     * frontend/public/MIVA_LIFE_logo_principal.png made 480px wide (shown at 120px, sharp on retina) and
     * all beige, like the website footer's logo, so it shows on the dark olive header.
     */
    private static final ClassPathResource LOGO = new ClassPathResource("mail/miva-logo.png");

    /**
     * Attaches the logo the header shows, inside the email (not linked from the website, so it shows
     * even when the email comes from a laptop). Call after mail.setText(...), on a multipart helper.
     */
    public static void addLogo(MimeMessageHelper mail) throws MessagingException {
        mail.addInline(LOGO_ID, LOGO, "image/png");
    }

    /** A box's colour: OK = olive (good news), WARNING = red (needs action). */
    public enum Tone { OK, WARNING }

    /**
     * The whole email: header, a title, the content (HTML built with the helpers below), the policy and
     * the footer.
     */
    public static String page(String title, String content) {
        return page(title, content, true);
    }

    /** Same look without the cancellation policy: for account emails (e.g. "set your password"). */
    public static String accountPage(String title, String content) {
        return page(title, content, false);
    }

    private static String page(String title, String content, boolean withPolicy) {
        return "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">"
                + "<title>" + escape(title) + "</title></head>"
                + "<body style=\"margin: 0; padding: 0; background: " + BEIGE + ";\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" "
                + "style=\"background: " + BEIGE + ";\"><tr><td align=\"center\" style=\"padding: 24px 12px;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" "
                + "style=\"max-width: 600px; border-collapse: separate;\">"
                // Header: the logo in beige on dark olive, attached to the email by addLogo
                + "<tr><td style=\"background: " + OLIVE_DARK + "; padding: 18px 32px; border-radius: 14px 14px 0 0;\">"
                + "<img src=\"cid:" + LOGO_ID + "\" width=\"120\" height=\"94\" alt=\"MIVA LIFE\" "
                + "style=\"display: block; width: 120px; height: auto; border: 0; font-family: " + SERIF
                + "; font-size: 22px; font-weight: 700; color: " + BEIGE + ";\"></td></tr>"
                // Olive accent line, like the website's footer border
                + "<tr><td style=\"height: 4px; line-height: 4px; font-size: 0; background: " + OLIVE + ";\">&nbsp;</td></tr>"
                // The message
                + "<tr><td style=\"background: #ffffff; padding: 32px; font-family: " + SANS + "; font-size: 15px; "
                + "line-height: 1.6; color: " + BLACK + ";\">"
                + "<h1 style=\"margin: 0 0 20px; font-family: " + SERIF + "; font-size: 24px; line-height: 1.25; "
                + "font-weight: 700; color: " + OLIVE_DARK + ";\">" + escape(title) + "</h1>"
                + content
                + (withPolicy ? CancellationPolicy.HTML : "")
                + "</td></tr>"
                // Footer
                + "<tr><td style=\"background: " + OLIVE_DARK + "; padding: 18px 32px; border-radius: 0 0 14px 14px; "
                + "font-family: " + SANS + "; font-size: 12px; line-height: 1.5; color: " + BEIGE + ";\">"
                + "<strong style=\"font-family: " + SERIF + "; letter-spacing: 2px;\">MIVA LIFE</strong>"
                + " &middot; MIVA Life LLC &middot; Florida</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    /** A big olive button linking to href (an https:// address, escaped here). */
    public static String button(String href, String label) {
        return "<p style=\"margin: 24px 0;\"><a href=\"" + escape(href) + "\" style=\"display: inline-block; "
                + "padding: 12px 24px; border-radius: 999px; background: " + OLIVE_DARK + "; color: " + BEIGE + "; "
                + "font-family: " + SANS + "; font-size: 15px; font-weight: 600; text-decoration: none;\">"
                + escape(label) + "</a></p>";
    }

    /** A paragraph of HTML. */
    public static String p(String html) {
        return "<p style=\"margin: 0 0 14px;\">" + html + "</p>";
    }

    /** A paragraph of plain text: escaped, line breaks kept (e.g. a message typed on the contact form). */
    public static String text(String plain) {
        return p(escape(plain).replace("\r\n", "\n").replace("\n", "<br>"));
    }

    /** A small olive heading inside the email, e.g. "Your classes". */
    public static String subheading(String text) {
        return "<p style=\"margin: 22px 0 8px; font-size: 12px; font-weight: 700; letter-spacing: 1.5px; "
                + "text-transform: uppercase; color: " + OLIVE + ";\">" + escape(text) + "</p>";
    }

    /** Label / value rows, e.g. details("Name", "Ana Lopez", "Email", "ana@example.com"). Values are escaped. */
    public static String details(String... labelsAndValues) {
        StringBuilder rows = new StringBuilder("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" "
                + "border=\"0\" style=\"margin: 0 0 16px; border-collapse: collapse;\">");
        for (int i = 0; i + 1 < labelsAndValues.length; i += 2) {
            rows.append("<tr><td style=\"padding: 4px 18px 4px 0; vertical-align: top; font-size: 13px; "
                            + "font-weight: 600; color: " + GRAY + "; white-space: nowrap;\">")
                    .append(escape(labelsAndValues[i])).append("</td>")
                    .append("<td style=\"padding: 4px 0; vertical-align: top;\">")
                    .append(escape(labelsAndValues[i + 1])).append("</td></tr>");
        }
        return rows.append("</table>").toString();
    }

    /** A highlighted box with a coloured left border (HTML inside). */
    public static String box(String html, Tone tone) {
        String border = tone == Tone.OK ? OLIVE : RED;
        String background = tone == Tone.OK ? "#f1f3e4" : "#fbeceb";
        return "<div style=\"margin: 0 0 18px; padding: 12px 16px; border-left: 4px solid " + border
                + "; border-radius: 6px; background: " + background + ";\">" + html + "</div>";
    }

    /** Text laid out in columns (a class summary): monospace on beige, spacing kept. Escaped. */
    public static String columns(String plain) {
        return "<pre style=\"margin: 0 0 18px; padding: 14px 16px; background: " + BEIGE + "; border-radius: 10px; "
                + "font-family: Menlo, Consolas, 'Courier New', monospace; font-size: 13px; line-height: 1.5; "
                + "color: " + BLACK + "; white-space: pre-wrap;\">" + escape(plain) + "</pre>";
    }

    /** "MIVA LIFE" under a message to a student. */
    public static String signature() {
        return "<p style=\"margin: 18px 0 0; font-family: " + SERIF + "; font-weight: 700; letter-spacing: 2px; "
                + "color: " + OLIVE_DARK + ";\">MIVA LIFE</p>";
    }

    /** A gray note, e.g. "Reply to this email to answer Ana directly." (HTML inside). */
    public static String note(String html) {
        return "<p style=\"margin: 18px 0 0; font-size: 13px; color: " + GRAY + ";\">" + html + "</p>";
    }

    /** Escapes text for HTML. */
    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
