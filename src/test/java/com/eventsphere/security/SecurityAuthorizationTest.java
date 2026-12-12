package com.eventsphere.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.multipart.support.MultipartFilter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAuthorizationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private UserDetailsService userDetailsService;
    @Autowired
    @Qualifier("organizerEventMultipartFilter")
    private FilterRegistrationBean<MultipartFilter> organizerEventMultipartFilter;

    @Test
    void organizerMultipartIsParsedBeforeSecurityAndOnlyOnCreateEventRoute() {
        assertTrue(organizerEventMultipartFilter.getOrder() < -100);
        assertEquals(
                java.util.Set.of("/organizer/events", "/organizer/events/*"),
                organizerEventMultipartFilter.getUrlPatterns());
    }

    @Test
    void seededOrganizerAuthorityAllowsOrganizerDashboardAndEventForm() throws Exception {
        var organizer = userDetailsService.loadUserByUsername("organizer1@eventsphere.edu");
        assertEquals(java.util.Set.of("ROLE_ORGANIZER"), organizer.getAuthorities().stream()
                .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                .collect(java.util.stream.Collectors.toSet()));

        mockMvc.perform(get("/organizer").with(user(organizer)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.view()
                        .name("organizer-dashboard"));
        mockMvc.perform(get("/organizer/events/new").with(user(organizer)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.view()
                        .name("event-form"));
    }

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
    @WithMockUser(roles="ORGANIZER")
    void organizerMultipartEventPostStillRequiresCsrf() throws Exception {
        mockMvc.perform(multipart("/organizer/events")
                        .file(new MockMultipartFile("poster", "", "application/octet-stream", new byte[0])))
                .andExpect(status().isForbidden());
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
