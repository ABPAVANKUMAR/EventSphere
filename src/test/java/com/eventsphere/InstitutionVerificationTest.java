package com.eventsphere;

import com.eventsphere.repository.InstitutionRepository;
import com.eventsphere.entity.Institution;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InstitutionVerificationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private InstitutionRepository institutions;
    @Autowired private UserDetailsService userDetailsService;

    private Institution unverifiedInstitution() {
        Institution i = new Institution();
        i.setName("Verification Test College");
        i.setCode("VTC99");
        i.setInstitutionType("Engineering College");
        i.setState("Karnataka");
        i.setCity("Bengaluru");
        i.setEmail("verify@vtd99.example.edu");
        i.setVerified(false);
        return institutions.save(i);
    }

    @Test
    void studentCannotVerifyInstitution() throws Exception {
        Institution i = unverifiedInstitution();
        var student = userDetailsService.loadUserByUsername("student1@eventsphere.edu");
        mockMvc.perform(post("/admin/institutions/" + i.getId() + "/verify")
                        .with(user(student)).with(csrf()))
                .andExpect(status().isForbidden());
        assertFalse(institutions.findById(i.getId()).orElseThrow().isVerified());
    }

    @Test
    void adminVerifiesInstitutionWithAuditFields() throws Exception {
        Institution i = unverifiedInstitution();
        var admin = userDetailsService.loadUserByUsername("admin@eventsphere.edu");
        mockMvc.perform(post("/admin/institutions/" + i.getId() + "/verify")
                        .with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        Institution saved = institutions.findById(i.getId()).orElseThrow();
        assertTrue(saved.isVerified());
        assertEquals("admin@eventsphere.edu", saved.getVerifiedBy());
        assertNotNull(saved.getVerifiedAt());
    }
}
