package com.eventsphere.controller;

import com.eventsphere.entity.Event;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.UserRepository;
import com.eventsphere.service.FileStorageService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.file.Path;
import java.util.NoSuchElementException;

@Controller
public class FileController {

    private final FileStorageService storage;
    private final EventRepository events;
    private final UserRepository users;

    public FileController(FileStorageService storage, EventRepository events, UserRepository users) {
        this.storage = storage;
        this.events = events;
        this.users = users;
    }

    @GetMapping("/files/{category}/{filename}")
    public ResponseEntity<FileSystemResource> serve(@PathVariable String category,
                                                      @PathVariable String filename,
                                                      Authentication authentication) {
        if (!category.equals("posters") && !category.equals("brochures")) {
            throw new NoSuchElementException("File not found");
        }
        String key = category + "/" + filename;
        Event event = category.equals("posters")
                ? events.findByPosterUrl(key).orElse(null)
                : events.findByBrochureUrl(key).orElse(null);
        if (event == null) {
            throw new NoSuchElementException("File not found");
        }
        if (!event.getStatus().isPublic() && !isOwnerOrAdmin(event, authentication)) {
            throw new AccessDeniedException("This file is not publicly available");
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
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + path.getFileName() + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(new FileSystemResource(path));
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
}
