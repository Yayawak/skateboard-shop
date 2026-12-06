package com.skateshop.storage.application;

import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * ADR-008. Keys look like {@code public/products/2026/10/uuid.jpg} or {@code private/proofs/...}. Public keys are
 * served at {@code /media/<key>}; private keys only through controllers that check authorization.
 */
public interface FileStorage {

    Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    Set<String> PROOF_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "application/pdf");

    StoredFile storePublic(MultipartFile file, String folder);

    StoredFile storePrivate(MultipartFile file, String folder);

    Resource load(String key);

    void delete(String key);

    static boolean isPublicKey(String key) {
        return key != null && key.startsWith("public/");
    }
}
