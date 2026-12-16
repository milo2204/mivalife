package com.miva.registrations;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.miva.i18n.Lang;

/**
 * The image of a Zelle receipt uploaded with a registration. It is never saved: it is only held in
 * memory to be emailed to the studio. Checked: a PNG, JPEG, WEBP or HEIC image (judged by its first
 * bytes, not its name or what the browser says) of at most 5 MB.
 *
 * @param contentType what the file really is, e.g. "image/png"
 * @param fileName    a safe name for the email attachment, e.g. "zelle-receipt.png"
 */
public record ReceiptFile(String contentType, String fileName, byte[] data) {

    /** Largest receipt accepted. Keep in step with spring.servlet.multipart.* and the payment page. */
    public static final int MAX_BYTES = 5 * 1024 * 1024;

    /** The uploaded part, checked; null when there is none (or it is empty). */
    public static ReceiptFile from(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_BYTES) {
            throw tooBig();
        }
        try {
            return of(file.getBytes());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Lang.t("The receipt couldn't be read. Please try again.",
                    "No pudimos leer el recibo. Por favor inténtalo de nuevo."));
        }
    }

    static ReceiptFile of(byte[] data) {
        if (data.length > MAX_BYTES) {
            throw tooBig();
        }
        String type = imageType(data);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    Lang.t("The receipt must be an image (PNG, JPEG, WEBP or HEIC).",
                            "El recibo debe ser una imagen (PNG, JPEG, WEBP o HEIC)."));
        }
        // Our own name, so nothing the student's device called the file ends up in the email
        return new ReceiptFile(type, "zelle-receipt." + type.substring("image/".length()), data);
    }

    /**
     * "image/png", "image/jpeg", "image/webp", "image/heic", or null when the bytes are none of these.
     * Also used for class photos (com.miva.admin.ClassPhoto).
     */
    public static String imageType(byte[] d) {
        if (startsWith(d, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        if (startsWith(d, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWith(d, 0, 'R', 'I', 'F', 'F') && startsWith(d, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }
        if (startsWith(d, 4, 'f', 't', 'y', 'p') && d.length >= 12) {
            String brand = new String(Arrays.copyOfRange(d, 8, 12), StandardCharsets.US_ASCII);
            if (Arrays.asList("heic", "heix", "heim", "heis", "mif1").contains(brand)) {
                return "image/heic";
            }
        }
        return null;
    }

    private static boolean startsWith(byte[] data, int offset, int... expected) {
        if (data.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((data[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static ResponseStatusException tooBig() {
        return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                Lang.t("The receipt is too big. Please upload an image of at most 5 MB.",
                        "El recibo es demasiado grande. Por favor sube una imagen de máximo 5 MB."));
    }
}
