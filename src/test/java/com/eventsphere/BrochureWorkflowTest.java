package com.eventsphere;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.BrochureService;
import com.eventsphere.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class BrochureWorkflowTest {

    private static final byte[] PDF_V1 = "%PDF-1.7 brochure v1 wrong date".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PDF_V2 = "%PDF-1.7 brochure v2 corrected date".getBytes(StandardCharsets.UTF_8);

    @Autowired private WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;

    @BeforeEach
    void buildMockMvcWithoutMultipartFilter() {
        // The production MultipartFilter (registered only for /organizer/events*)
        // re-parses the servlet body, which MockMvc multipart requests do not
        // serialize — parts would be lost. Without that filter the
        // MockMultipartHttpServletRequest binds files directly, as in a real
        // container where Tomcat supplies the parts.
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }
    @Autowired private UserRepository users;
    @Autowired private EventRepository events;
    @Autowired private EventCategoryRepository categories;
    @Autowired private EventBrochureRepository brochures;
    @Autowired private NotificationRepository notifications;
    @Autowired private BrochureService brochureService;
    @Autowired private FileStorageService fileStorage;

    private User admin() { return users.findByEmail("admin@eventsphere.edu").orElseThrow(); }
    private User organizer() { return users.findByEmail("organizer1@eventsphere.edu").orElseThrow(); }
    private User organizer2() { return users.findByEmail("organizer2@eventsphere.edu").orElseThrow(); }
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asAdmin() {
        return SecurityMockMvcRequestPostProcessors.user(admin().getEmail()).roles("ADMIN");
    }
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asOrganizer(User u) {
        return SecurityMockMvcRequestPostProcessors.user(u.getEmail()).roles("ORGANIZER");
    }

    private Event createPendingEventWithBrochure(String name) throws Exception {
        mockMvc.perform(multipart("/organizer/events")
                        .file(new MockMultipartFile("poster", "", "application/octet-stream", new byte[0]))
                        .file(new MockMultipartFile("brochure", "techfest-brochure.pdf", "application/pdf", PDF_V1))
                        .with(csrf()).with(asOrganizer(organizer()))
                        .param("name", name)
                        .param("shortDescription", "Brochure workflow test")
                        .param("fullDescription", "Generated for brochure workflow.")
                        .param("categoryId", categories.findAll().get(0).getId().toString())
                        .param("level", "INTRA_COLLEGE")
                        .param("participationType", "INDIVIDUAL")
                        .param("minTeamSize", "1").param("maxTeamSize", "1").param("capacity", "50")
                        .param("registrationClose", LocalDateTime.now().plusDays(2).withNano(0).toString())
                        .param("eventDate", LocalDate.now().plusDays(5).toString())
                        .param("startTime", LocalTime.of(9, 0).toString())
                        .param("endTime", LocalTime.of(17, 0).toString())
                        .param("venue", "Test Hall").param("city", "Bengaluru").param("state", "Karnataka")
                        .param("country", "India").param("online", "false")
                        .param("registrationFee", "0").param("rules", "Test rules")
                        .param("action", "submit"))
                .andExpect(status().is3xxRedirection());
        return events.findAll().stream().filter(e -> e.getName().equals(name)).findFirst().orElseThrow();
    }

    private Event directEvent(String name, EventStatus status) {
        User org = organizer();
        Event e = new Event();
        e.setName(name); e.setShortDescription("Direct"); e.setFullDescription("Direct event");
        e.setCategory(categories.findAll().get(0)); e.setLevel(EventLevel.INTRA_COLLEGE);
        e.setOrganizingInstitution(org.getInstitution()); e.setOrganizer(org);
        e.setParticipationType(ParticipationType.INDIVIDUAL); e.setMinTeamSize(1); e.setMaxTeamSize(1);
        e.setCapacity(25);
        e.setRegistrationOpen(LocalDateTime.now().minusDays(1));
        e.setRegistrationClose(LocalDateTime.now().plusDays(2));
        e.setEventDate(LocalDate.now().plusDays(5));
        e.setStartTime(LocalTime.of(9, 0)); e.setEndTime(LocalTime.of(17, 0));
        e.setVenue("Test venue"); e.setCity("Bengaluru"); e.setState("Karnataka"); e.setCountry("India");
        e.setStatus(status);
        return events.save(e);
    }

    @Test
    void completeBrochureLifecycleUploadCorrectionReuploadApprovalPublishAndStudentAccess() throws Exception {
        String name = "Brochure lifecycle " + UUID.randomUUID();
        Event event = createPendingEventWithBrochure(name);
        assertEquals(EventStatus.PENDING_APPROVAL, event.getStatus());

        // 1) Organizer uploaded v1 with metadata
        EventBrochure v1 = brochureService.latestBrochure(event).orElseThrow();
        assertEquals(1, v1.getVersionNumber());
        assertEquals("techfest-brochure.pdf", v1.getOriginalFilename());
        assertEquals("application/pdf", v1.getMimeType());
        assertEquals(PDF_V1.length, v1.getFileSize());
        assertEquals(BrochureStatus.PENDING, v1.getStatus());
        assertEquals(organizer().getId(), v1.getUploadedBy().getId());
        assertNotNull(v1.getUploadedAt());
        assertTrue(v1.getStoredFilename().startsWith("brochures/") && v1.getStoredFilename().endsWith(".pdf"));
        assertEquals(v1.getStoredFilename(), event.getBrochureUrl());

        // Pending brochure is NOT public, but organizer and admin can preview it
        mockMvc.perform(get("/files/" + v1.getStoredFilename()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/files/" + v1.getStoredFilename()).with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/pdf"));
        mockMvc.perform(get("/admin/events/approvals").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("techfest-brochure.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Preview brochure")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Download brochure")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Request corrected brochure")));

        // 2) Admin requests a correction (wrong date in brochure)
        mockMvc.perform(post("/admin/events/" + event.getId() + "/brochure/correction")
                        .with(csrf()).with(asAdmin())
                        .param("reason", "Brochure shows the wrong event date"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/events/approvals"));
        EventBrochure corrected = brochures.findById(v1.getId()).orElseThrow();
        assertEquals(BrochureStatus.CORRECTION_REQUESTED, corrected.getStatus());
        assertEquals("Brochure shows the wrong event date", corrected.getCorrectionReason());
        assertTrue(notifications.findByRecipientOrderByCreatedAtDesc(organizer()).stream()
                .anyMatch(n -> n.getMessage().contains("corrected brochure")));

        // Approval is blocked while a correction is outstanding — outdated brochure must not be published
        mockMvc.perform(post("/admin/events/" + event.getId() + "/approve").with(csrf()).with(asAdmin()))
                .andExpect(status().isBadRequest());
        assertEquals(EventStatus.PENDING_APPROVAL, events.findById(event.getId()).orElseThrow().getStatus());

        // 3) Another organizer cannot upload to this event
        mockMvc.perform(multipart("/organizer/events/" + event.getId() + "/brochure")
                        .file(new MockMultipartFile("brochure", "hijack.pdf", "application/pdf", PDF_V2))
                        .with(csrf()).with(asOrganizer(organizer2())))
                .andExpect(status().isForbidden());

        // 4) Organizer uploads corrected v2; v1 becomes SUPERSEDED history
        mockMvc.perform(multipart("/organizer/events/" + event.getId() + "/brochure")
                        .file(new MockMultipartFile("brochure", "corrected-brochure.pdf", "application/pdf", PDF_V2))
                        .with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizer/events/" + event.getId() + "/brochure"));
        EventBrochure v2 = brochureService.latestBrochure(event).orElseThrow();
        assertEquals(2, v2.getVersionNumber());
        assertEquals("corrected-brochure.pdf", v2.getOriginalFilename());
        assertEquals(BrochureStatus.PENDING, v2.getStatus());
        assertEquals(BrochureStatus.SUPERSEDED, brochures.findById(v1.getId()).orElseThrow().getStatus());
        assertEquals(v2.getStoredFilename(), events.findById(event.getId()).orElseThrow().getBrochureUrl());
        // Superseded v1 is no longer public either (event still not public)
        mockMvc.perform(get("/files/" + v1.getStoredFilename())).andExpect(status().isForbidden());

        // 5) Admin approves event + brochure together
        mockMvc.perform(post("/admin/events/" + event.getId() + "/approve").with(csrf()).with(asAdmin()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/events/approvals"));
        assertEquals(EventStatus.APPROVED, events.findById(event.getId()).orElseThrow().getStatus());
        EventBrochure approved = brochures.findById(v2.getId()).orElseThrow();
        assertEquals(BrochureStatus.APPROVED, approved.getStatus());
        assertEquals(admin().getEmail(), approved.getReviewedBy());
        assertNotNull(approved.getReviewedAt());

        // 6) Organizer publishes
        mockMvc.perform(post("/organizer/events/" + event.getId() + "/publish").with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().is3xxRedirection());
        assertEquals(EventStatus.PUBLISHED, events.findById(event.getId()).orElseThrow().getStatus());

        // 7) Student opens the event: official brochure section with preview + buttons
        mockMvc.perform(get("/events/" + event.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("OFFICIAL EVENT BROCHURE")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("corrected-brochure.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("View Brochure")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Download Brochure")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(v2.getStoredFilename())));

        // 8) Student views inline and downloads as attachment under the original filename
        mockMvc.perform(get("/files/" + v2.getStoredFilename()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/pdf"));
        mockMvc.perform(get("/files/" + v2.getStoredFilename()).param("download", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("corrected-brochure.pdf")));
    }

    @Test
    void publicEventWithoutBrochureShowsCleanEmptyMessage() throws Exception {
        Event event = directEvent("No brochure " + UUID.randomUUID(), EventStatus.PUBLISHED);
        mockMvc.perform(get("/events/" + event.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("OFFICIAL EVENT BROCHURE")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Brochure not available for this event yet.")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("brochure-viewer"))));
    }

    @Test
    void organizerCannotUploadSpoofedOrExecutableBrochure() throws Exception {
        Event draft = directEvent("Spoof upload " + UUID.randomUUID(), EventStatus.DRAFT);
        mockMvc.perform(multipart("/organizer/events/" + draft.getId() + "/brochure")
                        .file(new MockMultipartFile("brochure", "brochure.pdf", "application/pdf",
                                "this is not a pdf".getBytes(StandardCharsets.UTF_8)))
                        .with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/organizer/events/" + draft.getId() + "/brochure")
                        .file(new MockMultipartFile("brochure", "brochure.exe", "application/octet-stream",
                                new byte[]{0x4d, 0x5a, 1, 2, 3}))
                        .with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().isBadRequest());
        assertTrue(brochures.findByEventOrderByVersionNumberDesc(draft).isEmpty());
    }

    @Test
    void organizerBrochureAndEditPagesRenderCurrentBrochure() throws Exception {
        Event draft = directEvent("Brochure pages " + UUID.randomUUID(), EventStatus.DRAFT);
        var stored = fileStorage.storeBrochureFile(new MockMultipartFile(
                "brochure", "page-brochure.pdf", "application/pdf", PDF_V1));
        assertNotNull(stored);
        brochureService.registerUpload(draft, organizer(), stored);
        events.save(draft);

        mockMvc.perform(get("/organizer/events/" + draft.getId() + "/brochure").with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("page-brochure.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Version history")));
        mockMvc.perform(get("/organizer/events/" + draft.getId() + "/edit").with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("EVENT BROCHURE")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("page-brochure.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Remove current brochure")));
        mockMvc.perform(get("/organizer/events/new").with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("EVENT BROCHURE")));
    }

    @Test
    void storedBrochureFileCarriesMetadata() throws Exception {
        FileStorageService storage = new FileStorageService(Files.createTempDirectory("brochure-meta").toString());
        var stored = storage.storeBrochureFile(new MockMultipartFile(
                "brochure", "My Brochure.pdf", "application/pdf", PDF_V2));
        assertNotNull(stored);
        assertEquals("My Brochure.pdf", stored.originalFilename());
        assertEquals("application/pdf", stored.contentType());
        assertEquals(PDF_V2.length, stored.size());
        assertTrue(stored.key().endsWith(".pdf") && !stored.key().contains("My Brochure"));
        assertTrue(Files.exists(storage.resolve(stored.key())));
    }
}
