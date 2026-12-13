package com.eventsphere;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.FileStorageService;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Regression tests for the production brochure LazyInitializationException
 * (FileController serving a detached lazy Event proxy) and registration routing.
 */
@SpringBootTest
@Transactional
class ProductionBugfixRegressionTest {

    private static final byte[] PDF = "%PDF-1.7 regression brochure".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired private WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;

    @Autowired private UserRepository users;
    @Autowired private EventRepository events;
    @Autowired private EventCategoryRepository categories;
    @Autowired private EventBrochureRepository brochures;
    @Autowired private RegistrationRepository registrations;
    @Autowired private FileStorageService fileStorage;

    @BeforeEach
    void buildMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private User organizer() { return users.findByEmail("organizer1@eventsphere.edu").orElseThrow(); }
    private User student1() { return users.findByEmail("student1@eventsphere.edu").orElseThrow(); }
    private User student2() { return users.findByEmail("student2@eventsphere.edu").orElseThrow(); }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asStudent(User u) {
        return SecurityMockMvcRequestPostProcessors.user(u.getEmail()).roles("STUDENT");
    }

    private Event directEvent(String name, EventStatus status, int capacity, EventLevel level) {
        User org = organizer();
        Event e = new Event();
        e.setName(name); e.setShortDescription("Regression"); e.setFullDescription("Regression event");
        e.setCategory(categories.findAll().get(0)); e.setLevel(level);
        e.setOrganizingInstitution(org.getInstitution()); e.setOrganizer(org);
        e.setParticipationType(ParticipationType.INDIVIDUAL); e.setMinTeamSize(1); e.setMaxTeamSize(1);
        e.setCapacity(capacity);
        e.setRegistrationOpen(LocalDateTime.now().minusDays(1));
        e.setRegistrationClose(LocalDateTime.now().plusDays(2));
        e.setEventDate(LocalDate.now().plusDays(5));
        e.setStartTime(LocalTime.of(9, 0)); e.setEndTime(LocalTime.of(17, 0));
        e.setVenue("Test venue"); e.setCity("Bengaluru"); e.setState("Karnataka"); e.setCountry("India");
        e.setStatus(status);
        return events.save(e);
    }

    private void writeStoredFile(String key, byte[] bytes) throws Exception {
        Path path = fileStorage.resolve(key);
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
    }

    private EventBrochure brochureRow(Event event, BrochureStatus status, String key) {
        EventBrochure b = new EventBrochure();
        b.setEvent(event); b.setVersionNumber(1);
        b.setOriginalFilename("brochure.pdf"); b.setStoredFilename(key);
        b.setMimeType("application/pdf"); b.setFileSize(PDF.length);
        b.setUploadedBy(organizer()); b.setStatus(status);
        return brochures.save(b);
    }

    // ---------- Task 1: file delivery ----------

    @Test
    void approvedBrochureDownloadedByPublicVisitor() throws Exception {
        Event event = directEvent("Pub brochure " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);
        String key = "brochures/" + UUID.randomUUID() + ".pdf";
        writeStoredFile(key, PDF);
        brochureRow(event, BrochureStatus.APPROVED, key);

        mockMvc.perform(get("/files/" + key))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(content().bytes(PDF));
    }

    @Test
    void approvedPosterDeliveredToPublicVisitor() throws Exception {
        Event event = directEvent("Pub poster " + UUID.randomUUID(), EventStatus.APPROVED, 10, EventLevel.INTER_COLLEGE);
        String key = "posters/" + UUID.randomUUID() + ".png";
        writeStoredFile(key, PNG);
        event.setPosterUrl(key);
        events.save(event);

        mockMvc.perform(get("/files/" + key))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG));
    }

    @Test
    void unapprovedBrochureDeniedToPublicVisitor() throws Exception {
        Event event = directEvent("Pending brochure " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);
        String key = "brochures/" + UUID.randomUUID() + ".pdf";
        writeStoredFile(key, PDF);
        brochureRow(event, BrochureStatus.PENDING, key);

        mockMvc.perform(get("/files/" + key))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingPhysicalFileReturns404() throws Exception {
        Event event = directEvent("Missing file " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);
        String key = "brochures/" + UUID.randomUUID() + ".pdf";
        brochureRow(event, BrochureStatus.APPROVED, key); // physical file intentionally not written

        mockMvc.perform(get("/files/" + key))
                .andExpect(status().isNotFound());
    }

    @Test
    void fetchJoinInitializesLazyEventAssociation() {
        Event event = directEvent("Fetch join " + UUID.randomUUID(), EventStatus.APPROVED, 10, EventLevel.INTER_COLLEGE);
        String key = "brochures/" + UUID.randomUUID() + ".pdf";
        brochureRow(event, BrochureStatus.APPROVED, key);

        EventBrochure fetched = brochures.findByStoredFilenameWithEvent(key).orElseThrow();
        assertTrue(Hibernate.isInitialized(fetched.getEvent()), "event must be fetch-joined, not a lazy proxy");
        assertTrue(Hibernate.isInitialized(fetched.getEvent().getOrganizer()), "organizer must be initialized");
        assertEquals(EventStatus.APPROVED, fetched.getEvent().getStatus());
    }

    // ---------- Task 2: registration routing ----------

    @Test
    void studentPostRegistrationWithCsrfSucceeds() throws Exception {
        Event event = directEvent("Register ok " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);
        User student = student1();

        mockMvc.perform(post("/events/" + event.getId() + "/register")
                        .with(asStudent(student)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/registrations?success"));

        assertTrue(registrations.findByEventAndStudent(event, student).isPresent());
    }

    @Test
    void duplicateRegistrationRemainsPrevented() throws Exception {
        Event event = directEvent("Register dup " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);
        User student = student1();

        mockMvc.perform(post("/events/" + event.getId() + "/register")
                        .with(asStudent(student)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/events/" + event.getId() + "/register")
                        .with(asStudent(student)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("event-detail"))
                .andExpect(model().attributeExists("error"));

        assertEquals(1, registrations.countByEventAndStatusIn(event,
                List.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED, RegistrationStatus.CONFIRMED)));
    }

    @Test
    void anonymousRegistrationRedirectsToLogin() throws Exception {
        Event event = directEvent("Register anon " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);

        mockMvc.perform(post("/events/" + event.getId() + "/register").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        assertEquals(0, registrations.countByEventAndStatusIn(event,
                List.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED, RegistrationStatus.CONFIRMED)));
    }

    @Test
    void getRegisterEndpointDoesNotReturn500() throws Exception {
        Event event = directEvent("Register GET " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);

        mockMvc.perform(get("/events/" + event.getId() + "/register"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/events/" + event.getId()));
        mockMvc.perform(get("/events/" + event.getId() + "/register").with(asStudent(student1())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/events/" + event.getId()));
    }

    @Test
    void loginReturnToIsHonoredAfterAuthentication() throws Exception {
        Event event = directEvent("Login return " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 10, EventLevel.INTER_COLLEGE);

        MvcResult loginPage = mockMvc.perform(get("/login").param("returnTo", "/events/" + event.getId()))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginPage.getRequest().getSession(false);
        assertNotNull(session);
        assertEquals("/events/" + event.getId(), session.getAttribute("returnTo"));

        mockMvc.perform(post("/login")
                        .session(session)
                        .with(csrf())
                        .param("username", "student1@eventsphere.edu")
                        .param("password", "password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/events/" + event.getId()));
    }

    @Test
    void capacityLimitWaitlistsSecondStudent() throws Exception {
        Event event = directEvent("Register cap " + UUID.randomUUID(), EventStatus.REGISTRATION_OPEN, 1, EventLevel.INTER_COLLEGE);

        mockMvc.perform(post("/events/" + event.getId() + "/register")
                        .with(asStudent(student1())).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/events/" + event.getId() + "/register")
                        .with(asStudent(student2())).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEquals(RegistrationStatus.CONFIRMED,
                registrations.findByEventAndStudent(event, student1()).orElseThrow().getStatus());
        assertEquals(RegistrationStatus.WAITLISTED,
                registrations.findByEventAndStudent(event, student2()).orElseThrow().getStatus());
    }

    @Test
    void closedRegistrationWindowRemainsBlocked() throws Exception {
        Event event = directEvent("Register closed " + UUID.randomUUID(), EventStatus.REGISTRATION_CLOSED, 10, EventLevel.INTER_COLLEGE);
        User student = student1();

        mockMvc.perform(post("/events/" + event.getId() + "/register")
                        .with(asStudent(student)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("event-detail"))
                .andExpect(model().attributeExists("error"));
        assertTrue(registrations.findByEventAndStudent(event, student).isEmpty());
    }

    // ---------- Task 3: exception handling ----------

    @Test
    void unsupportedMethodReturns405Not500() throws Exception {
        mockMvc.perform(post("/events").with(asStudent(student1())).with(csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(view().name("error/405"));
    }
}
