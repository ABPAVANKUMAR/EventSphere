package com.eventsphere.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAuthorizationTest {
    @Autowired private MockMvc mockMvc;

    @Test
    void anonymousUserCannotOpenAdminArea() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles="STUDENT")
    void studentCannotOpenAdminArea() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles="ORGANIZER")
    void organizerCannotOpenInstitutionArea() throws Exception {
        mockMvc.perform(get("/institution")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles="STUDENT")
    void studentCannotOpenOrganizerArea() throws Exception {
        mockMvc.perform(get("/organizer")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles="STUDENT")
    void studentRegistrationPostRequiresCsrf() throws Exception {
        mockMvc.perform(post("/events/1/register")).andExpect(status().isForbidden());
    }

    @Test
    void anonymousRegistrationPostReachesRegistrationWorkflowWhenCsrfIsValid() throws Exception {
        mockMvc.perform(post("/register/student")
                        .with(csrf())
                        .param("fullName","")
                        .param("email","invalid"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.view()
                        .name("register-student"));
    }
}
