package com.eventsphere;

import com.eventsphere.entity.*;
import com.eventsphere.repository.EventCategoryRepository;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminEventApprovalPageTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @Autowired private EventRepository events;
    @Autowired private EventCategoryRepository categories;

    private User admin() { return users.findByEmail("admin@eventsphere.edu").orElseThrow(); }
    private User organizer() { return users.findByEmail("organizer1@eventsphere.edu").orElseThrow(); }

    private Event pendingEvent(String name) {
        User org = organizer();
        Event e = new Event();
        e.setName(name);
        e.setShortDescription("Approval workspace test");
        e.setFullDescription("Generated for Admin Event Approval Management tests.");
        e.setCategory(categories.findAll().get(0));
        e.setLevel(EventLevel.INTRA_COLLEGE);
        e.setOrganizingInstitution(org.getInstitution());
        e.setOrganizer(org);
        e.setParticipationType(ParticipationType.INDIVIDUAL);
        e.setMinTeamSize(1); e.setMaxTeamSize(1); e.setCapacity(25);
        e.setRegistrationOpen(LocalDateTime.now().minusDays(1));
        e.setRegistrationClose(LocalDateTime.now().plusDays(2));
        e.setEventDate(LocalDate.now().plusDays(5));
        e.setStartTime(LocalTime.of(9, 0)); e.setEndTime(LocalTime.of(17, 0));
        e.setVenue("Test venue");
        e.setCity(org.getInstitution().getCity()); e.setState(org.getInstitution().getState());
        e.setCountry(org.getInstitution().getCountry());
        e.setStatus(EventStatus.PENDING_APPROVAL);
        return events.save(e);
    }

    @Test
    void adminCanOpenApprovalWorkspaceWithQueueCounts() throws Exception {
        Event pending = pendingEvent("Approval queue " + UUID.randomUUID());
        mockMvc.perform(get("/admin/events/approvals").with(user(admin().getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-event-approvals"))
                .andExpect(model().attributeExists("pendingEvents"))
                .andExpect(model().attributeExists("pendingCount"))
                .andExpect(model().attributeExists("approvedCount"))
                .andExpect(model().attributeExists("rejectedCount"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event Approval Management")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(pending.getName())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Approve and publish")));
    }

    @Test
    void rejectingPendingEventStoresReasonAndRedirectsToWorkspace() throws Exception {
        Event pending = pendingEvent("Reject queue " + UUID.randomUUID());
        mockMvc.perform(post("/admin/events/" + pending.getId() + "/reject")
                        .with(csrf()).with(user(admin().getEmail()).roles("ADMIN"))
                        .param("reason", "Add venue and eligibility details"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/events/approvals"));
        Event saved = events.findById(pending.getId()).orElseThrow();
        assertEquals(EventStatus.REJECTED, saved.getStatus());
        assertEquals("Add venue and eligibility details", saved.getRejectionReason());
    }

    @Test
    void rejectingNonPendingEventIsBadRequest() throws Exception {
        Event pending = pendingEvent("Reject twice " + UUID.randomUUID());
        pending.setStatus(EventStatus.APPROVED);
        events.save(pending);
        mockMvc.perform(post("/admin/events/" + pending.getId() + "/reject")
                        .with(csrf()).with(user(admin().getEmail()).roles("ADMIN"))
                        .param("reason", "Too late"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotOpenApprovalWorkspace() throws Exception {
        mockMvc.perform(get("/admin/events/approvals")).andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotOpenApprovalWorkspace() throws Exception {
        mockMvc.perform(get("/admin/events/approvals")).andExpect(status().is3xxRedirection());
    }
}
