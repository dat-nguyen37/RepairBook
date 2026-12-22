package com.repairbook.file.infrastructure;

import com.repairbook.common.error.BusinessException;
import com.repairbook.file.application.FileStorage;
import com.repairbook.file.domain.ImageMagicBytesValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private static final int THUMBNAIL_MAX_DIM = 320;
    private final Path rootDir;

    public LocalFileStorage(@Value("${app.storage.local-dir:./data/uploads}") String localDir) {
        this.rootDir = Path.of(localDir).toAbsolutePath().normalize();
    }

    @Override
    public StoredImage storeImage(String folder, String originalFilename, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException("EMPTY_FILE", "Tệp ảnh không được rỗng.", HttpStatus.BAD_REQUEST);
        }
        if (bytes.length > ImageMagicBytesValidator.MAX_IMAGE_BYTES) {
            throw new BusinessException(
                    "FILE_TOO_LARGE",
                    "Ảnh hóa đơn vượt quá dung lượng tối đa 10 MB.",
                    HttpStatus.BAD_REQUEST
            );
        }
        var detected = ImageMagicBytesValidator.detect(bytes)
                .orElseThrow(() -> new BusinessException(
                        "INVALID_FILE_TYPE",
                        "Chỉ chấp nhận tệp ảnh hợp lệ định dạng JPEG, PNG hoặc WebP.",
                        HttpStatus.BAD_REQUEST
                ));

        String safeFolder = sanitizeFolder(folder);
        String uuid = UUID.randomUUID().toString();
        String storageKey = safeFolder + "/" + uuid + "." + detected.extension();
        writeBytes(storageKey, bytes);

        String thumbnailKey = null;
        byte[] thumbBytes = tryBuildThumbnail(bytes);
        if (thumbBytes != null && thumbBytes.length > 0) {
            thumbnailKey = safeFolder + "/thumb_" + uuid + ".jpg";
            writeBytes(thumbnailKey, thumbBytes);
        }

        return new StoredImage(storageKey, thumbnailKey, detected.contentType(), bytes.length);
    }

    @Override
    public byte[] load(String storageKey) {
        Path target = resolveSafe(storageKey);
        if (!Files.exists(target)) {
            throw new BusinessException("FILE_NOT_FOUND", "Không tìm thấy tệp đính kèm.", HttpStatus.NOT_FOUND);
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new BusinessException("FILE_READ_FAILED", "Không thể đọc tệp đính kèm.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        Path target = resolveSafe(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // Bỏ qua lỗi dọn dẹp tệp vật lý
        }
    }

    private void writeBytes(String storageKey, byte[] bytes) {
        Path target = resolveSafe(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new BusinessException("FILE_STORE_FAILED", "Không thể lưu tệp ảnh.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private Path resolveSafe(String storageKey) {
        Path resolved = rootDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new BusinessException("INVALID_STORAGE_KEY", "Đường dẫn tệp không hợp lệ.", HttpStatus.BAD_REQUEST);
        }
        return resolved;
    }

    private String sanitizeFolder(String folder) {
        if (folder == null || folder.isBlank()) {
            return "misc";
        }
        return folder.replaceAll("[^a-zA-Z0-9_-]", "");
    }

    private byte[] tryBuildThumbnail(byte[] originalBytes) {
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(originalBytes));
            if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) {
                return null;
            }
            int w = src.getWidth();
            int h = src.getHeight();
            double scale = Math.min(1.0, (double) THUMBNAIL_MAX_DIM / Math.max(w, h));
            int targetW = Math.max(1, (int) Math.round(w * scale));
            int targetH = Math.max(1, (int) Math.round(h * scale));

            BufferedImage resized = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = resized.createGraphics();
            g.drawImage(src.getScaledInstance(targetW, targetH, Image.SCALE_SMOOTH), 0, 0, null);
            g.dispose();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(resized, "jpg", baos);
            return baos.toByteArray();
        } catch (Exception ignored) {
            return null;
        }
    }
}
