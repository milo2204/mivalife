package com.miva.mail;

import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

/** Reads a part of a built email in tests: its plain text or its HTML, searching nested multiparts. */
public final class MailParts {

    private MailParts() {
    }

    public static String plain(MimeMessage mail) throws Exception {
        return part(mail, "text/plain");
    }

    public static String html(MimeMessage mail) throws Exception {
        return part(mail, "text/html");
    }

    /** The body part of this type (e.g. "text/html"), not an attachment. */
    public static String part(MimeMessage mail, String type) throws Exception {
        mail.saveChanges();
        String found = partOf(mail, type);
        if (found == null) {
            throw new AssertionError("no " + type + " part");
        }
        return found;
    }

    private static String partOf(Part part, String type) throws Exception {
        if (part.isMimeType(type) && !Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            return (String) part.getContent();
        }
        if (part.getContent() instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String found = partOf(multipart.getBodyPart(i), type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
