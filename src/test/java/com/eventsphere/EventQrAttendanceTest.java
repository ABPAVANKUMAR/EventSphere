package com.eventsphere;

import com.eventsphere.entity.Attendance;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.Registration;
import com.eventsphere.entity.RegistrationStatus;
import com.eventsphere.repository.AttendanceRepository;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.RegistrationRepository;
import com.eventsphere.repository.UserRepository;
import com.eventsphere.service.EventQrPassService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EventQrAttendanceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDetailsService userDetailsService;
    @Autowired private EventRepository events;
    @Autowired private UserRepository users;
    @Autowired private RegistrationRepository registrations;
    @Autowired private AttendanceRepository attendance;
    @Autowired private EventQrPassService qrPasses;

    private Registration confirmedRegistration(String reference) {
        var event = events.findByStatus(EventStatus.APPROVED).stream().findFirst().orElseThrow();
        var student = users.findByEmailIgnoreCase("student1@eventsphere.edu").orElseThrow();
        Registration r = registrations.findByEventAndStudent(event, student).orElseGet(() -> {
            Registration created = new Registration();
            created.setEvent(event);
            created.setStudent(student);
            created.setReference(reference);
            return created;
        });
        r.setStatus(RegistrationStatus.CONFIRMED);
        r.setReference(reference);
        return registrations.save(r);
    }

    @Test
    void organizerScanMarksAttendanceOnceAndDuplicateScanIsDetected() throws Exception {
        Registration registration = confirmedRegistration("QRTEST001");
        var organizer = userDetailsService.loadUserByUsername("organizer1@eventsphere.edu");
        String code = qrPasses.passCode("QRTEST001");

        mockMvc.perform(post("/organizer/events/" + registration.getEvent().getId() + "/attendance/scan")
                        .with(user(organizer)).with(csrf()).param("passCode", code))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizer/events/" + registration.getEvent().getId() + "/registrations"))
                .andExpect(flash().attribute("message", org.hamcrest.Matchers.containsString("Checked in")));

        Attendance saved = attendance.findByEventAndStudent(registration.getEvent(), registration.getStudent()).orElseThrow();
        assertTrue(saved.isPresent());
        Instant firstMarkedAt = saved.getMarkedAt();

        mockMvc.perform(post("/organizer/events/" + registration.getEvent().getId() + "/attendance/scan")
                        .with(user(organizer)).with(csrf()).param("passCode", code))
                .andExpect(flash().attribute("message", org.hamcrest.Matchers.containsString("Already checked in")));

        Attendance after = attendance.findByEventAndStudent(registration.getEvent(), registration.getStudent()).orElseThrow();
        assertEquals(firstMarkedAt, after.getMarkedAt());
    }

    @Test
    void tamperedPassIsRejectedAndStudentCannotScan() throws Exception {
        Registration registration = confirmedRegistration("QRTEST002");
        var organizer = userDetailsService.loadUserByUsername("organizer1@eventsphere.edu");

        mockMvc.perform(post("/organizer/events/" + registration.getEvent().getId() + "/attendance/scan")
                        .with(user(organizer)).with(csrf()).param("passCode", "QRTEST002.forged"))
                .andExpect(flash().attribute("error", org.hamcrest.Matchers.containsString("Invalid event pass")));

        var student = userDetailsService.loadUserByUsername("student1@eventsphere.edu");
        mockMvc.perform(post("/organizer/events/" + registration.getEvent().getId() + "/attendance/scan")
                        .with(user(student)).with(csrf()).param("passCode", qrPasses.passCode("QRTEST002")))
                .andExpect(status().isForbidden());
    }
}
