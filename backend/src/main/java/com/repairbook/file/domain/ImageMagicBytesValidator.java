package com.repairbook.file.domain;

import java.util.Optional;

/**
 * Kiểm tra loại ảnh thực tế dựa trên magic bytes (JPEG, PNG, WebP) và dung lượng tối đa 10 MB.
 */
public final class ImageMagicBytesValidator {

    public static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;

    private ImageMagicBytesValidator() {
    }

    public record DetectedImage(String contentType, String extension) {
    }

    public static Optional<DetectedImage> detect(byte[] data) {
        if (data == null || data.length < 12) {
            return Optional.empty();
        }
        // JPEG: FF D8 FF
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return Optional.of(new DetectedImage("image/jpeg", "jpg"));
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((data[0] & 0xFF) == 0x89
                && data[1] == 0x50
                && data[2] == 0x4E
                && data[3] == 0x47
                && data[4] == 0x0D
                && data[5] == 0x0A
                && data[6] == 0x1A
                && data[7] == 0x0A) {
            return Optional.of(new DetectedImage("image/png", "png"));
        }
        // WebP: RIFF....WEBP
        if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return Optional.of(new DetectedImage("image/webp", "webp"));
        }
        return Optional.empty();
    }
}
