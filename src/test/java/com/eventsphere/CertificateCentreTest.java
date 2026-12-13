package com.eventsphere;

import com.eventsphere.entity.Certificate;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.repository.CertificateRepository;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CertificateCentreTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDetailsService userDetailsService;
    @Autowired private UserRepository users;
    @Autowired private EventRepository events;
    @Autowired private CertificateRepository certificates;

    private Certificate issue(String reference, String studentEmail, String type) {
        var event = events.findByStatus(EventStatus.APPROVED).stream().findFirst().orElseThrow();
        var student = users.findByEmailIgnoreCase(studentEmail).orElseThrow();
        Certificate c = new Certificate();
        c.setReference(reference);
        c.setEvent(event);
        c.setStudent(student);
        c.setType(type);
        c.setIssuedBy("Test Organizer <organizer@eventsphere.edu>");
        return certificates.save(c);
    }

    @Test
    void studentSeesOnlyOwnCertificatesInCentre() throws Exception {
        issue("CERT-OWN-001", "student1@eventsphere.edu", "Participation");
        issue("CERT-OTHER-002", "student2@eventsphere.edu", "Participation");
        var student = userDetailsService.loadUserByUsername("student1@eventsphere.edu");
        mockMvc.perform(get("/student/certificates").with(user(student)))
                .andExpect(status().isOk())
                .andExpect(view().name("certificate-centre"))
                .andExpect(content().string(containsString("CERT-OWN-001")))
                .andExpect(content().string(not(containsString("CERT-OTHER-002"))));
    }

    @Test
    void anonymousUserIsRedirectedToLoginForCertificateCentre() throws Exception {
        mockMvc.perform(get("/student/certificates"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void publicVerificationShowsCertificateDetails() throws Exception {
        issue("CERT-PUBLIC-003", "student1@eventsphere.edu", "Winner");
        mockMvc.perform(get("/certificates/verify/CERT-PUBLIC-003"))
                .andExpect(status().isOk())
                .andExpect(view().name("certificate-verification"))
                .andExpect(content().string(containsString("Winner")));
    }
}
