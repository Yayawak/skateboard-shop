package com.skateshop.storage.application;

import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** Stores files on local disk under {@code shop.storage.root}. Swap for an S3/R2 implementation later. */
@Component
class LocalFileStorage implements FileStorage {

    static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path root;

    LocalFileStorage(ShopProperties props) {
        this.root = Path.of(props.storage().root()).toAbsolutePath().normalize();
    }

    @Override
    public StoredFile storePublic(MultipartFile file, String folder) {
        return store(file, "public/" + folder, IMAGE_TYPES);
    }

    @Override
    public StoredFile storePrivate(MultipartFile file, String folder) {
        return store(file, "private/" + folder, PROOF_TYPES);
    }

    private StoredFile store(MultipartFile file, String prefix, Set<String> allowed) {
        if (file == null || file.isEmpty()) {
            throw new DomainException("error.file.empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new DomainException("error.file.tooLarge", 5);
        }
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(12);
            String type = FileTypeSniffer.detect(head)
                    .filter(allowed::contains)
                    .orElseThrow(() -> new DomainException("error.file.invalidType"));
            LocalDate today = LocalDate.now();
            String key = "%s/%d/%02d/%s.%s".formatted(prefix, today.getYear(), today.getMonthValue(),
                    UUID.randomUUID(), FileTypeSniffer.extension(type));
            Path target = resolve(key);
            Files.createDirectories(target.getParent());
            try (InputStream all = file.getInputStream()) {
                Files.copy(all, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredFile(key, type, file.getSize());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store file", e);
        }
    }

    /** Used by seeders/tests to store raw bytes. */
    StoredFile storeBytes(byte[] bytes, String key) throws IOException {
        Path target = resolve(key);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
        return new StoredFile(key, FileTypeSniffer.contentTypeForKey(key), bytes.length);
    }

    @Override
    public Resource load(String key) {
        Path path = resolve(key);
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("file");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Path traversal guard: resolved path must stay inside root. */
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new NotFoundException("file");
        }
        return path;
    }
}
