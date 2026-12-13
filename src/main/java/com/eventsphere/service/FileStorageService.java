package com.eventsphere.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024;

    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private static final Map<String, String> EXTENSION_BY_CONTENT_TYPE = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "application/pdf", "pdf");

    private final Path root;

    public FileStorageService(@Value("${app.storage.path:./uploads}") String storagePath) {
        this.root = Path.of(storagePath).toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public String storePoster(MultipartFile file) throws IOException {
        StoredFile stored = store(file, "posters", IMAGE_TYPES, "Only JPG, PNG and WebP posters are allowed");
        return stored == null ? null : stored.key();
    }

    public String storeBrochure(MultipartFile file) throws IOException {
        StoredFile stored = storeBrochureFile(file);
        return stored == null ? null : stored.key();
    }

    /** Stores a brochure and returns its metadata (key, MIME type, size, original filename). */
    public StoredFile storeBrochureFile(MultipartFile file) throws IOException {
        Set<String> allowed = Set.of("application/pdf", "image/jpeg", "image/png", "image/webp");
        return store(file, "brochures", allowed, "Brochures must be PDF, JPG, PNG or WebP");
    }

    /** Validates an upload (size, content type, magic bytes) without writing it. Used by event preview. */
    public void validatePoster(MultipartFile file) throws IOException {
        validateFile(file, IMAGE_TYPES, "Only JPG, PNG and WebP posters are allowed");
    }

    public void validateBrochure(MultipartFile file) throws IOException {
        validateFile(file, Set.of("application/pdf", "image/jpeg", "image/png", "image/webp"),
                "Brochures must be PDF, JPG, PNG or WebP");
    }

    private void validateFile(MultipartFile file, Set<String> allowedTypes, String typeMessage) throws IOException {
        if (file == null || file.isEmpty()) {
            return;
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Uploaded file exceeds the 5 MB limit");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!allowedTypes.contains(contentType)) {
            throw new IllegalArgumentException(typeMessage);
        }
        if (!matchesMagicBytes(contentType, file.getBytes())) {
            throw new IllegalArgumentException("File contents do not match a supported PDF or image format");
        }
    }

    public record StoredFile(String key, String contentType, long size, String originalFilename) {}

    private StoredFile store(MultipartFile file, String category, Set<String> allowedTypes, String typeMessage) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File must not exceed 5 MB");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!allowedTypes.contains(contentType)) {
            throw new IllegalArgumentException(typeMessage);
        }
        byte[] bytes = file.getBytes();
        if (!matchesMagicBytes(contentType, bytes)) {
            throw new IllegalArgumentException("File contents do not match a supported PDF or image format");
        }
        String extension = EXTENSION_BY_CONTENT_TYPE.get(contentType);
        String filename = UUID.randomUUID() + "." + extension;
        Path directory = root.resolve(category);
        Files.createDirectories(directory);
        Path target = directory.resolve(filename).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        Files.copy(new java.io.ByteArrayInputStream(bytes), target, StandardCopyOption.REPLACE_EXISTING);
        String original = file.getOriginalFilename();
        String safeOriginal = original == null || original.isBlank() ? filename : original;
        if (safeOriginal.length() > 255) safeOriginal = safeOriginal.substring(safeOriginal.length() - 255);
        return new StoredFile(category + "/" + filename, contentType, bytes.length, safeOriginal);
    }

    static boolean matchesMagicBytes(String contentType, byte[] bytes) {
        return switch (contentType) {
            case "application/pdf" -> bytes.length >= 5
                    && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
            case "image/jpeg" -> bytes.length >= 3 && (bytes[0] & 0xff) == 0xff
                    && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff;
            case "image/png" -> bytes.length >= 8 && (bytes[0] & 0xff) == 0x89
                    && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                    && (bytes[4] & 0xff) == 0x0d && (bytes[5] & 0xff) == 0x0a
                    && (bytes[6] & 0xff) == 0x1a && (bytes[7] & 0xff) == 0x0a;
            case "image/webp" -> bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I'
                    && bytes[2] == 'F' && bytes[3] == 'F' && bytes[8] == 'W'
                    && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
    }

    public Path resolve(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("File key is required");
        }
        Path resolved = root.resolve(key).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        return resolved;
    }

    public boolean exists(String key) {
        try {
            return Files.isRegularFile(resolve(key));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public static String contentTypeFor(String key) {
        String lower = key == null ? "" : key.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }
}
