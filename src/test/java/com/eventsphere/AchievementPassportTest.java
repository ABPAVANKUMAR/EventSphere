package com.eventsphere;

import com.eventsphere.entity.University;
import com.eventsphere.repository.StudentProfileRepository;
import com.eventsphere.repository.UniversityRepository;
import com.eventsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AchievementPassportTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @Autowired private StudentProfileRepository profiles;
    @Autowired private UniversityRepository universities;
    @Autowired private UserDetailsService userDetailsService;

    @Test
    void privatePassportIsNotFoundAndPublicPassportLoads() throws Exception {
        var student = users.findByEmailIgnoreCase("student1@eventsphere.edu").orElseThrow();
        var profile = profiles.findByUser(student).orElseThrow();
        profile.setPublicProfile(false);
        profiles.save(profile);

        mockMvc.perform(get("/passport/" + student.getId()))
                .andExpect(status().isNotFound());

        profile.setPublicProfile(true);
        profiles.save(profile);

        mockMvc.perform(get("/passport/" + student.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("passport"))
                .andExpect(content().string(containsString(student.getFullName())));
    }

    @Test
    void adminVerifiesUniversityStudentCannot() throws Exception {
        University u = new University();
        u.setName("Passport Test University");
        u.setCode("PTU99");
        u.setLocation("Bengaluru");
        u.setState("Karnataka");
        u.setVerified(false);
        u = universities.save(u);

        var student = userDetailsService.loadUserByUsername("student1@eventsphere.edu");
        mockMvc.perform(post("/admin/universities/" + u.getId() + "/verify")
                        .with(user(student)).with(csrf()))
                .andExpect(status().isForbidden());

        var admin = userDetailsService.loadUserByUsername("admin@eventsphere.edu");
        mockMvc.perform(post("/admin/universities/" + u.getId() + "/verify")
                        .with(user(admin)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertTrue(universities.findById(u.getId()).orElseThrow().isVerified());
        assertNotNull(universities.findById(u.getId()).orElseThrow());
    }
}
