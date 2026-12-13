package com.eventsphere;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class OrganizerCreateEventWorkflowTest {

    private static final byte[] PDF = "%PDF-1.7 workflow brochure".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 1, 2, 3, 4};

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private UserRepository users;
    @Autowired private EventRepository events;
    @Autowired private EventCategoryRepository categories;
    @Autowired private EventBrochureRepository brochures;
    private MockMvc mockMvc;

    @BeforeEach
    void buildMockMvc() {
        // See BrochureWorkflowTest: avoid the production MultipartFilter in MockMvc
        // (it re-parses an unserialized body and drops parts).
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private User admin() { return users.findByEmail("admin@eventsphere.edu").orElseThrow(); }
    private User organizer() { return users.findByEmail("organizer1@eventsphere.edu").orElseThrow(); }
    private User organizer2() { return users.findByEmail("organizer2@eventsphere.edu").orElseThrow(); }
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asAdmin() {
        return SecurityMockMvcRequestPostProcessors.user(admin().getEmail()).roles("ADMIN");
    }
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asOrganizer(User u) {
        return SecurityMockMvcRequestPostProcessors.user(u.getEmail()).roles("ORGANIZER");
    }

    private String freshToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/organizer/events/new").with(asOrganizer(organizer())))
                .andExpect(status().isOk()).andReturn();
        Matcher m = Pattern.compile("name=\"submissionToken\" value=\"([^\"]+)\"")
                .matcher(result.getResponse().getContentAsString());
        assertTrue(m.find(), "submission token rendered on create form");
        return m.group(1);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder createRequest(
            String name, String action, String token) {
        LocalDate start = LocalDate.now().plusDays(10);
        return multipart("/organizer/events")
                .file(new MockMultipartFile("poster", "poster.png", "image/png", PNG))
                .file(new MockMultipartFile("brochure", "workflow-brochure.pdf", "application/pdf", PDF))
                .with(csrf()).with(asOrganizer(organizer()))
                .param("name", name)
                .param("shortDescription", "Workflow test event")
                .param("fullDescription", "Full workflow description for tests.")
                .param("categoryId", categories.findAll().get(0).getId().toString())
                .param("level", "INTER_COLLEGE")
                .param("participationType", "TEAM")
                .param("minTeamSize", "2").param("maxTeamSize", "4").param("capacity", "120")
                .param("eventDate", start.toString())
                .param("endDate", start.plusDays(1).toString())
                .param("startTime", LocalTime.of(9, 0).toString())
                .param("endTime", LocalTime.of(17, 0).toString())
                .param("registrationOpen", LocalDateTime.now().plusDays(1).withNano(0).toString())
                .param("registrationClose", LocalDateTime.now().plusDays(5).withNano(0).toString())
                .param("venue", "Main Auditorium").param("city", "Bengaluru").param("state", "Karnataka")
                .param("country", "India").param("mode", "hybrid")
                .param("meetingLink", "https://meet.example.test/workflow")
                .param("registrationFee", "100").param("rules", "Be on time")
                .param("contactEmail", "organizer1@eventsphere.edu").param("contactPhone", "9999999999")
                .param("submissionToken", token)
                .param("action", action);
    }

    private Event byName(String name) {
        return events.findAll().stream().filter(e -> e.getName().equals(name)).findFirst().orElseThrow();
    }
    private long countByName(String name) {
        return events.findAll().stream().filter(e -> e.getName().equals(name)).count();
    }

    @Test
    void organizerCanFindCreateButtonAndCompleteFormIsOffered() throws Exception {
        mockMvc.perform(get("/organizer").with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("+ CREATE NEW EVENT")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/organizer/events/new")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/organizer/events\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/organizer/brochures")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/organizer/notifications")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/organizer/profile")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Logout")));

        mockMvc.perform(get("/organizer/events/new").with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(view().name("event-form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Basic Information")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event Schedule")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event end date")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hybrid")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("EVENT BROCHURE")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Save as Draft")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Preview Event")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Submit for Admin Approval")));
    }

    @Test
    void draftDuplicateGuardSubmitConfirmationAndAdminLifecycle() throws Exception {
        String name = "Create workflow " + UUID.randomUUID();
        String token = freshToken();

        // Save draft with poster + brochure; duplicate token resubmit must not create a second event
        mockMvc.perform(createRequest(name, "draft", token))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/organizer"));
        mockMvc.perform(createRequest(name, "draft", token))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/organizer"));
        assertEquals(1, countByName(name));
        Event draft = byName(name);
        assertEquals(EventStatus.DRAFT, draft.getStatus());
        assertTrue(draft.isHybrid() && draft.isOnline());
        assertEquals(draft.getEventDate().plusDays(1), draft.getEndDate());
        assertEquals("organizer1@eventsphere.edu", draft.getContactEmail());
        assertNotNull(draft.getPosterUrl());
        var brochure = brochures.findByEventOrderByVersionNumberDesc(draft).stream().findFirst().orElseThrow();
        assertEquals(BrochureStatus.PENDING, brochure.getStatus());
        assertEquals("workflow-brochure.pdf", brochure.getOriginalFilename());

        // My Events shows it under Draft, not Pending
        mockMvc.perform(get("/organizer/events").param("filter", "draft").with(asOrganizer(organizer())))
                .andExpect(status().isOk()).andExpect(view().name("organizer-events"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(name)));

        // Submit for approval -> confirmation page; second submit is rejected (duplicate guard by status)
        mockMvc.perform(post("/organizer/events/" + draft.getId() + "/submit").with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizer/events/" + draft.getId() + "/success"));
        mockMvc.perform(post("/organizer/events/" + draft.getId() + "/submit").with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().isBadRequest());

        Event submitted = byName(name);
        assertEquals(EventStatus.PENDING_APPROVAL, submitted.getStatus());
        assertNotNull(submitted.getSubmittedAt());
        mockMvc.perform(get("/organizer/events/" + draft.getId() + "/success").with(asOrganizer(organizer())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("YOUR EVENT APPLICATION HAS BEEN SUBMITTED!")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ES-APP-" + draft.getId())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event submitted")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Admin review")));

        // Admin sees the application with brochure + modification/postponement actions
        mockMvc.perform(get("/admin/events/approvals").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(name)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("workflow-brochure.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Request modifications")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Recommend postponement")));

        // Admin requests modifications -> organizer sees it in My Events (modification filter) + notifications
        mockMvc.perform(post("/admin/events/" + draft.getId() + "/request-modifications")
                        .with(csrf()).with(asAdmin()).param("reason", "Add judging criteria to the rules"))
                .andExpect(status().is3xxRedirection());
        assertEquals(EventStatus.REQUIRES_MODIFICATION, byName(name).getStatus());
        mockMvc.perform(get("/organizer/events").param("filter", "modification").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(name)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Add judging criteria")));
        mockMvc.perform(get("/organizer/notifications").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("requested modifications")));
        mockMvc.perform(get("/organizer/brochures").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("workflow-brochure.pdf")));
        mockMvc.perform(get("/organizer/profile").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("organizer1@eventsphere.edu")));

        // Organizer edits and resubmits via the edit form
        LocalDate start = LocalDate.now().plusDays(10);
        mockMvc.perform(multipart("/organizer/events/" + draft.getId())
                        .file(new MockMultipartFile("poster", "", "application/octet-stream", new byte[0]))
                        .file(new MockMultipartFile("brochure", "", "application/octet-stream", new byte[0]))
                        .with(csrf()).with(asOrganizer(organizer()))
                        .param("name", name)
                        .param("shortDescription", "Workflow test event")
                        .param("fullDescription", "Full workflow description for tests.")
                        .param("eventDate", start.toString()).param("endDate", start.plusDays(1).toString())
                        .param("startTime", "09:00").param("endTime", "17:00")
                        .param("registrationClose", LocalDateTime.now().plusDays(5).withNano(0).toString())
                        .param("venue", "Main Auditorium").param("city", "Bengaluru").param("state", "Karnataka")
                        .param("country", "India").param("mode", "hybrid")
                        .param("meetingLink", "https://meet.example.test/workflow")
                        .param("registrationFee", "100").param("rules", "Be on time. Judging: relevance 40%, execution 60%.")
                        .param("capacity", "120").param("contactEmail", "organizer1@eventsphere.edu")
                        .param("action", "submit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizer/events/" + draft.getId() + "/success"));
        assertEquals(EventStatus.PENDING_APPROVAL, byName(name).getStatus());

        // Admin recommends postponement -> organizer filter sees it; resubmit -> admin approves
        mockMvc.perform(post("/admin/events/" + draft.getId() + "/postpone")
                        .with(csrf()).with(asAdmin()).param("reason", "Clashes with university exams"))
                .andExpect(status().is3xxRedirection());
        assertEquals(EventStatus.POSTPONED, byName(name).getStatus());
        mockMvc.perform(get("/organizer/events").param("filter", "postponed").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(name)));
        mockMvc.perform(post("/organizer/events/" + draft.getId() + "/submit").with(csrf()).with(asOrganizer(organizer())))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/admin/events/" + draft.getId() + "/approve").with(csrf()).with(asAdmin()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/events/approvals"));
        assertEquals(EventStatus.APPROVED, byName(name).getStatus());
        assertEquals(BrochureStatus.APPROVED,
                brochures.findByEventOrderByVersionNumberDesc(byName(name)).stream().findFirst().orElseThrow().getStatus());

        // Organizer sees the approval
        mockMvc.perform(get("/organizer/events").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("APPROVED")));
        mockMvc.perform(get("/organizer/events/" + draft.getId() + "/success").with(asOrganizer(organizer())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event approved")));
    }

    @Test
    void previewDoesNotPersistEvent() throws Exception {
        String name = "Preview only " + UUID.randomUUID();
        long before = events.count();
        mockMvc.perform(createRequest(name, "preview", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("organizer-event-preview"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(name)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data:image/png")));
        assertEquals(before, events.count());
        assertEquals(0, countByName(name));
    }

    @Test
    void invalidSubmissionIsRejectedOnServerAndCreatesNothing() throws Exception {
        String name = "Invalid dates " + UUID.randomUUID();
        LocalDate start = LocalDate.now().plusDays(10);
        mockMvc.perform(multipart("/organizer/events")
                        .file(new MockMultipartFile("poster", "", "application/octet-stream", new byte[0]))
                        .file(new MockMultipartFile("brochure", "", "application/octet-stream", new byte[0]))
                        .with(csrf()).with(asOrganizer(organizer()))
                        .param("name", name).param("shortDescription", "Bad dates")
                        .param("fullDescription", "Bad dates event")
                        .param("categoryId", categories.findAll().get(0).getId().toString())
                        .param("level", "INTRA_COLLEGE").param("participationType", "INDIVIDUAL")
                        .param("minTeamSize", "1").param("maxTeamSize", "1").param("capacity", "10")
                        .param("eventDate", start.toString()).param("endDate", start.minusDays(2).toString())
                        .param("startTime", "09:00").param("endTime", "17:00")
                        .param("registrationClose", LocalDateTime.now().plusDays(5).withNano(0).toString())
                        .param("venue", "Hall").param("city", "Bengaluru").param("state", "Karnataka")
                        .param("country", "India").param("online", "false")
                        .param("registrationFee", "0").param("rules", "Rules")
                        .param("action", "submit"))
                .andExpect(status().isOk())
                .andExpect(view().name("event-form"))
                .andExpect(model().attributeExists("error"));
        assertEquals(0, countByName(name));
    }

    private Event directPendingOwnedBy(User owner, String name) {
        Event e = new Event();
        e.setName(name); e.setShortDescription("Direct"); e.setFullDescription("Direct event");
        e.setCategory(categories.findAll().get(0)); e.setLevel(EventLevel.INTRA_COLLEGE);
        e.setOrganizingInstitution(owner.getInstitution() != null ? owner.getInstitution() : organizer().getInstitution());
        e.setOrganizer(owner);
        e.setParticipationType(ParticipationType.INDIVIDUAL); e.setMinTeamSize(1); e.setMaxTeamSize(1);
        e.setCapacity(25);
        e.setRegistrationOpen(LocalDateTime.now().minusDays(1));
        e.setRegistrationClose(LocalDateTime.now().plusDays(2));
        e.setEventDate(LocalDate.now().plusDays(5));
        e.setStartTime(LocalTime.of(9, 0)); e.setEndTime(LocalTime.of(17, 0));
        e.setVenue("Test venue"); e.setCity("Bengaluru"); e.setState("Karnataka"); e.setCountry("India");
        e.setStatus(EventStatus.PENDING_APPROVAL);
        return events.save(e);
    }

    @Test
    void ownershipAndRoleGuards() throws Exception {
        Event mine = directPendingOwnedBy(organizer(), "Owned by organizer1 " + UUID.randomUUID());
        // Another organizer cannot view confirmation, edit, submit or touch the brochure
        mockMvc.perform(get("/organizer/events/" + mine.getId() + "/success").with(asOrganizer(organizer2())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/organizer/events/" + mine.getId() + "/edit").with(asOrganizer(organizer2())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizer/events/" + mine.getId() + "/submit").with(csrf()).with(asOrganizer(organizer2())))
                .andExpect(status().isForbidden());
        // Unpublished event is not visible to students
        mockMvc.perform(get("/events/" + mine.getId())).andExpect(status().isNotFound());

        // An admin who is also the organizer cannot approve their own event
        Event adminOwned = directPendingOwnedBy(admin(), "Admin owned " + UUID.randomUUID());
        mockMvc.perform(post("/admin/events/" + adminOwned.getId() + "/approve").with(csrf()).with(asAdmin()))
                .andExpect(status().isForbidden());
        assertEquals(EventStatus.PENDING_APPROVAL, events.findById(adminOwned.getId()).orElseThrow().getStatus());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotAccessCreateEvent() throws Exception {
        mockMvc.perform(get("/organizer/events/new")).andExpect(status().isForbidden());
        mockMvc.perform(get("/organizer")).andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotAccessCreateEvent() throws Exception {
        mockMvc.perform(get("/organizer/events/new")).andExpect(status().is3xxRedirection());
    }
}
