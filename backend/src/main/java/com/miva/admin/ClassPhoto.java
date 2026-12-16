package com.miva.admin;

import java.io.IOException;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.miva.registrations.ReceiptFile;

/**
 * A photo uploaded for a class card, checked: a JPEG, PNG or WEBP image (judged by its first bytes, not
 * its name or what the browser says, so nothing else is ever served from the studio's address) of at
 * most 5 MB. HEIC is refused because most browsers can't show it. The admin page shrinks photos before
 * sending them, so they are usually far smaller.
 *
 * @param contentType what the file really is, e.g. "image/jpeg"
 */
public record ClassPhoto(String contentType, byte[] data) {

    /** Largest photo accepted. Keep in step with spring.servlet.multipart.* */
    public static final int MAX_BYTES = 5 * 1024 * 1024;

    private static final Set<String> SHOWN_BY_BROWSERS = Set.of("image/jpeg", "image/png", "image/webp");

    public static ClassPhoto from(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a photo to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw tooBig();
        }
        try {
            return of(file.getBytes());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The photo couldn't be read. Please try again.");
        }
    }

    static ClassPhoto of(byte[] data) {
        if (data.length > MAX_BYTES) {
            throw tooBig();
        }
        String type = ReceiptFile.imageType(data);
        if (type == null || !SHOWN_BY_BROWSERS.contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The photo must be a JPEG, PNG or WEBP image.");
        }
        return new ClassPhoto(type, data);
    }

    private static ResponseStatusException tooBig() {
        return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The photo is too big. Please use one of at most 5 MB.");
    }
}
