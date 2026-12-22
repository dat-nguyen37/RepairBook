package com.repairbook.file.domain;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ImageMagicBytesValidatorTest {

    @Test
    void detectsJpegPngAndWebp() {
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1};
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};
        byte[] webp = new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};

        assertThat(ImageMagicBytesValidator.detect(jpeg))
                .isPresent()
                .get()
                .extracting(ImageMagicBytesValidator.DetectedImage::contentType)
                .isEqualTo("image/jpeg");

        assertThat(ImageMagicBytesValidator.detect(png))
                .isPresent()
                .get()
                .extracting(ImageMagicBytesValidator.DetectedImage::contentType)
                .isEqualTo("image/png");

        assertThat(ImageMagicBytesValidator.detect(webp))
                .isPresent()
                .get()
                .extracting(ImageMagicBytesValidator.DetectedImage::contentType)
                .isEqualTo("image/webp");
    }

    @Test
    void rejectsSpoofedNonImagePayload() {
        byte[] spoofedText = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        assertThat(ImageMagicBytesValidator.detect(spoofedText)).isEmpty();
        assertThat(ImageMagicBytesValidator.detect(new byte[]{1, 2, 3})).isEmpty();
        assertThat(ImageMagicBytesValidator.detect(null)).isEmpty();
    }
}
