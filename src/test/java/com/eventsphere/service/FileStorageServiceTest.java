package com.eventsphere.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageServiceTest {

    private static final byte[] PDF = "%PDF-1.7 fake content".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private static final byte[] PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 1, 2, 3};

    @TempDir
    Path tempDir;

    private MultipartFile file(String name, String contentType, byte[] bytes) {
        return new MockMultipartFile(name, "evil.exe", contentType, bytes);
    }

    @Test
    void storesBrochureWithGeneratedSafeNameAndExtensionFromContentType() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        String key = service.storeBrochure(file("brochure", "application/pdf", PDF));
        assertTrue(key.startsWith("brochures/"), key);
        assertTrue(key.endsWith(".pdf"), key);
        assertFalse(key.contains("evil"), key);
        assertTrue(Files.exists(service.resolve(key)));
        assertEquals("application/pdf", FileStorageService.contentTypeFor(key));
    }

    @Test
    void storesPosterPng() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        String key = service.storePoster(file("poster", "image/png", PNG));
        assertTrue(key.startsWith("posters/"), key);
        assertTrue(key.endsWith(".png"), key);
    }

    @Test
    void rejectsSpoofedMagicBytes() {
        FileStorageService service = new FileStorageService(tempDir.toString());
        MultipartFile spoofed = file("brochure", "application/pdf", "not a pdf at all".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> service.storeBrochure(spoofed));
    }

    @Test
    void rejectsUnsupportedContentTypeAndOversize() {
        FileStorageService service = new FileStorageService(tempDir.toString());
        assertThrows(IllegalArgumentException.class,
                () -> service.storePoster(file("poster", "application/pdf", PDF)));
        byte[] oversize = new byte[(int) FileStorageService.MAX_FILE_SIZE + 1];
        System.arraycopy(PDF, 0, oversize, 0, PDF.length);
        assertThrows(IllegalArgumentException.class,
                () -> service.storeBrochure(file("brochure", "application/pdf", oversize)));
    }

    @Test
    void emptyFileStoresNothing() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        assertNull(service.storePoster(file("poster", "image/png", new byte[0])));
        assertNull(service.storeBrochure(null));
    }

    @Test
    void rejectsPathTraversal() {
        FileStorageService service = new FileStorageService(tempDir.toString());
        assertThrows(IllegalArgumentException.class, () -> service.resolve("../secret.txt"));
        assertThrows(IllegalArgumentException.class, () -> service.resolve("brochures/../../secret.txt"));
        assertFalse(service.exists("../secret.txt"));
    }
}
