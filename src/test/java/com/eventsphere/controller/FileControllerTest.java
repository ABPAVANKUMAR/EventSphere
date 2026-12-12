package com.eventsphere.controller;

import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.User;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.UserRepository;
import com.eventsphere.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.FileSystemResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FileControllerTest {

    @TempDir
    Path tempDir;

    private FileController controller(Event event) throws Exception {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        Path brochures = tempDir.resolve("brochures");
        Files.createDirectories(brochures);
        Files.write(brochures.resolve("abc.pdf"), "%PDF-1.7 test".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        EventRepository events = mock(EventRepository.class);
        when(events.findByBrochureUrl("brochures/abc.pdf")).thenReturn(Optional.ofNullable(event));
        return new FileController(storage, events, mock(UserRepository.class));
    }

    private Event eventWithStatus(EventStatus status) {
        Event event = new Event();
        event.setId(1L);
        event.setStatus(status);
        User organizer = new User();
        organizer.setId(99L);
        event.setOrganizer(organizer);
        return event;
    }

    @Test
    void servesBrochureOfPublicEventAnonymously() throws Exception {
        FileController controller = controller(eventWithStatus(EventStatus.APPROVED));
        ResponseEntity<FileSystemResource> response = controller.serve("brochures", "abc.pdf", null);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("application/pdf", response.getHeaders().getFirst("Content-Type"));
    }

    @Test
    void blocksBrochureOfDraftEventForAnonymous() throws Exception {
        FileController controller = controller(eventWithStatus(EventStatus.DRAFT));
        assertThrows(AccessDeniedException.class, () -> controller.serve("brochures", "abc.pdf", null));
    }

    @Test
    void blocksUnknownCategoryAndMissingFile() throws Exception {
        FileController controller = controller(eventWithStatus(EventStatus.APPROVED));
        assertThrows(NoSuchElementException.class, () -> controller.serve("secrets", "abc.pdf", null));
        assertThrows(NoSuchElementException.class, () -> controller.serve("brochures", "missing.pdf", null));
    }

    @Test
    void servesDraftBrochureToOwningOrganizer() throws Exception {
        FileController controller = controller(eventWithStatus(EventStatus.DRAFT));
        UserRepository users = mock(UserRepository.class);
        User owner = new User();
        owner.setId(99L);
        when(users.findByEmailIgnoreCase("owner@eventsphere.edu")).thenReturn(Optional.of(owner));
        FileController withUsers = new FileController(
                new FileStorageService(tempDir.toString()),
                controllerEvents(controller), users);
        Authentication auth = new UsernamePasswordAuthenticationToken("owner@eventsphere.edu", null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ORGANIZER")));
        ResponseEntity<FileSystemResource> response = withUsers.serve("brochures", "abc.pdf", auth);
        assertEquals(200, response.getStatusCode().value());
    }

    private EventRepository controllerEvents(FileController controller) {
        EventRepository events = mock(EventRepository.class);
        when(events.findByBrochureUrl("brochures/abc.pdf")).thenReturn(Optional.of(eventWithStatus(EventStatus.DRAFT)));
        return events;
    }
}
