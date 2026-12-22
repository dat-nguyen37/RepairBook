package com.repairbook.file.application;

public interface FileStorage {

    record StoredImage(
            String storageKey,
            String thumbnailKey,
            String contentType,
            long sizeBytes
    ) {
    }

    StoredImage storeImage(String folder, String originalFilename, byte[] bytes);

    byte[] load(String storageKey);

    void delete(String storageKey);
}
