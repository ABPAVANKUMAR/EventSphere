package com.eventsphere.security;

import com.eventsphere.entity.Role;
import com.eventsphere.entity.User;
import com.eventsphere.repository.RoleRepository;
import com.eventsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminDualRoleLoginTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private PasswordEncoder encoder;
    @Autowired private CustomUserDetailsService userDetailsService;

    private User createDualRoleUser(String email, Role... userRoles) {
        User user = new User();
        user.setEmail(email);
        user.setFullName("Dual Role Admin");
        user.setPassword(encoder.encode("password"));
        user.setActive(true);
        for (Role role : userRoles) {
            user.getRoles().add(role);
        }
        return users.save(user);
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", email)
                        .param("password", "password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void adminWithBothStudentAndAdminRolesReachesAdminDashboard() throws Exception {
        Role student = roles.findByName("STUDENT").orElseThrow();
        Role admin = roles.findByName("ADMIN").orElseThrow();
        createDualRoleUser("dual.admin@example.com", student, admin);

        MockHttpSession session = login("dual.admin@example.com");

        mockMvc.perform(get("/").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        mockMvc.perform(get("/admin").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-dashboard"));
    }

    @Test
    void adminAuthoritiesAreProducedFromDatabaseRoles() {
        Role student = roles.findByName("STUDENT").orElseThrow();
        Role admin = roles.findByName("ADMIN").orElseThrow();
        createDualRoleUser("authorities.admin@example.com", student, admin);

        var authorities = userDetailsService.loadUserByUsername("authorities.admin@example.com")
                .getAuthorities().stream().map(Object::toString).collect(java.util.stream.Collectors.toSet());

        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.Set.of("ROLE_STUDENT", "ROLE_ADMIN"), authorities);
    }

    @Test
    void adminWithWhitespacePaddedRoleNameStillReachesAdminDashboard() throws Exception {
        Role student = roles.findByName("STUDENT").orElseThrow();
        Role paddedAdmin = roles.save(new Role("ADMIN "));
        createDualRoleUser("padded.admin@example.com", student, paddedAdmin);

        MockHttpSession session = login("padded.admin@example.com");

        mockMvc.perform(get("/").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        mockMvc.perform(get("/admin").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-dashboard"));
    }
}
