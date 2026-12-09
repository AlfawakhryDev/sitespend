package com.sitespend.receipt;

import com.sitespend.common.BusinessRuleException;

/** Accepts only real images and PDFs, judged by their first bytes rather than the name the client sent. */
public final class ReceiptFiles {

    public static final int MAX_BYTES = 8 * 1024 * 1024;

    private ReceiptFiles() {
    }

    public record Kind(String mediaType, String extension) {
    }

    public static Kind detect(byte[] b) {
        if (b == null || b.length < 12) {
            throw new BusinessRuleException("The file is empty or too small to be a receipt");
        }
        if (b.length > MAX_BYTES) {
            throw new BusinessRuleException("Receipts can be at most 8 MB");
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new Kind("image/jpeg", "jpg");
        }
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return new Kind("image/png", "png");
        }
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B'
                && b[11] == 'P') {
            return new Kind("image/webp", "webp");
        }
        if (b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return new Kind("application/pdf", "pdf");
        }
        throw new BusinessRuleException("Upload a JPG, PNG, WebP or PDF receipt");
    }
}
