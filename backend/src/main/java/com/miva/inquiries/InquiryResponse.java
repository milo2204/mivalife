package com.miva.inquiries;

import java.time.Instant;

/** Reply to POST /api/inquiries. Mirrored by InquiryResponse in frontend/src/types.ts. */
public record InquiryResponse(String status, Instant receivedAt) {

    public static InquiryResponse received() {
        return new InquiryResponse("received", Instant.now());
    }
}
