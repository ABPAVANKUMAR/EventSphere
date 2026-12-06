package com.eventsphere.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

@Service
public class CloudinaryUploadService {

    private final Cloudinary cloudinary;

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;

    private static final Set<String> IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    public CloudinaryUploadService(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    public String uploadPoster(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Poster must not exceed 5 MB"
            );
        }

        String contentType = file.getContentType();

        if (contentType == null || !IMAGE_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "Only JPG, PNG and WebP posters are allowed"
            );
        }

        Map<?, ?> result = cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                        "folder", "eventsphere/posters",
                        "resource_type", "image"
                )
        );

        return result.get("secure_url").toString();
    }

    public String uploadBrochure(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Brochure must not exceed 5 MB"
            );
        }

        String contentType = file.getContentType();
        String normalizedContentType = contentType == null
                ? ""
                : contentType.toLowerCase(java.util.Locale.ROOT);
        if (!"application/pdf".equals(normalizedContentType) && !IMAGE_TYPES.contains(normalizedContentType)) {
            throw new IllegalArgumentException(
                    "Brochures must be PDF, JPG, PNG or WebP"
            );
        }

        byte[] bytes = file.getBytes();
        boolean validPdf = "application/pdf".equals(normalizedContentType)
                && bytes.length >= 5
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F'
                && bytes[4] == '-';
        boolean validImage = switch (normalizedContentType) {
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
        if (!validPdf && !validImage) {
            throw new IllegalArgumentException("Brochure contents do not match a supported PDF or image format");
        }

        Map<?, ?> result = cloudinary.uploader().upload(
                bytes,
                ObjectUtils.asMap(
                        "folder", "eventsphere/brochures",
                        "resource_type", validPdf ? "raw" : "image",
                        "use_filename", false
                )
        );

        return result.get("secure_url").toString();
    }
}
