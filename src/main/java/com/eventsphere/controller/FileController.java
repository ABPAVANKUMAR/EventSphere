package com.eventsphere.controller;

import com.eventsphere.entity.BrochureStatus;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventBrochure;
import com.eventsphere.repository.EventBrochureRepository;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.UserRepository;
import com.eventsphere.service.FileStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.NoSuchElementException;

@Controller
public class FileController {

    private final FileStorageService storage;
    private final EventRepository events;
    private final UserRepository users;
    private final EventBrochureRepository brochures;

    @Autowired
    public FileController(FileStorageService storage, EventRepository events, UserRepository users,
                          EventBrochureRepository brochures) {
        this.storage = storage;
        this.events = events;
        this.users = users;
        this.brochures = brochures;
    }

    /** Kept for existing unit tests / direct calls; brochure repository may be absent (legacy path). */
    public FileController(FileStorageService storage, EventRepository events, UserRepository users) {
        this(storage, events, users, null);
    }

    @GetMapping("/files/{category}/{filename}")
    @Transactional(readOnly = true)
    public ResponseEntity<FileSystemResource> serve(@PathVariable String category,
                                                      @PathVariable String filename,
                                                      @RequestParam(defaultValue = "false") boolean download,
                                                      Authentication authentication) {
        if (!category.equals("posters") && !category.equals("brochures")) {
            throw new NoSuchElementException("File not found");
        }
        String key = category + "/" + filename;
        EventBrochure brochure = null;
        Event event;
        if (category.equals("brochures") && brochures != null) {
            // Fetch-joined event+organizer: all authorization metadata is materialized
            // while the transaction/session is still active (no lazy proxy access later).
            brochure = brochures.findByStoredFilenameWithEvent(key)
                    .or(() -> brochures.findByStoredFilename(key))
                    .orElse(null);
        }
        if (brochure != null) {
            event = brochure.getEvent();
            boolean ownerOrAdmin = isOwnerOrAdmin(event, authentication);
            boolean allowed = ownerOrAdmin
                    || (brochure.getStatus() == BrochureStatus.APPROVED && event.getStatus().isPublic());
            if (!allowed) {
                throw new AccessDeniedException("This brochure is not publicly available");
            }
        } else {
            event = category.equals("posters")
                    ? events.findByPosterUrl(key).orElse(null)
                    : events.findByBrochureUrl(key).orElse(null);
            if (event == null) {
                throw new NoSuchElementException("File not found");
            }
            if (!event.getStatus().isPublic() && !isOwnerOrAdmin(event, authentication)) {
                throw new AccessDeniedException("This file is not publicly available");
            }
        }
        Path path;
        try {
            path = storage.resolve(key);
        } catch (IllegalArgumentException ex) {
            throw new NoSuchElementException("File not found");
        }
        if (!storage.exists(key)) {
            throw new NoSuchElementException("File not found");
        }
        String contentType = FileStorageService.contentTypeFor(key);
        String disposition;
        if (download) {
            String downloadName = brochure != null && brochure.getOriginalFilename() != null
                    && !brochure.getOriginalFilename().isBlank()
                    ? brochure.getOriginalFilename() : path.getFileName().toString();
            disposition = "attachment; filename=\"" + asciiFallback(downloadName) + "\"; filename*=UTF-8''" + percentEncode(downloadName);
        } else {
            disposition = "inline; filename=\"" + path.getFileName() + "\"";
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(contentType))
                .body(new FileSystemResource(path));
    }

    public ResponseEntity<FileSystemResource> serve(String category, String filename, Authentication authentication) {
        return serve(category, filename, false, authentication);
    }

    private boolean isOwnerOrAdmin(Event event, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return false;
        }
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (admin) return true;
        return users.findByEmailIgnoreCase(authentication.getName())
                .map(u -> u.getId().equals(event.getOrganizer().getId()))
                .orElse(false);
    }

    private static String asciiFallback(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) {
            sb.append(c > 31 && c < 127 && c != '"' && c != '\\' && c != '/' ? c : '_');
        }
        String result = sb.toString().trim();
        return result.isBlank() ? "brochure.pdf" : result;
    }

    private static String percentEncode(String value) {
        StringBuilder sb = new StringBuilder();
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xff;
            boolean unreserved = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '.' || c == '-' || c == '_';
            if (unreserved) sb.append((char) c);
            else sb.append('%').append(String.format("%02X", c));
        }
        return sb.toString();
    }
}
