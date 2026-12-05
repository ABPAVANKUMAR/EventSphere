package com.eventsphere;

import com.eventsphere.entity.Department;
import com.eventsphere.entity.Institution;
import com.eventsphere.entity.StudentProfile;
import com.eventsphere.entity.User;
import com.eventsphere.repository.DepartmentRepository;
import com.eventsphere.repository.InstitutionRepository;
import com.eventsphere.repository.OrganizerProfileRepository;
import com.eventsphere.repository.StudentProfileRepository;
import com.eventsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StudentRegistrationWorkflowTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @Autowired private StudentProfileRepository profiles;
    @Autowired private InstitutionRepository institutions;
    @Autowired private DepartmentRepository departments;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserDetailsService userDetailsService;
    @Autowired private OrganizerProfileRepository organizerProfiles;

    @Test
    void anonymousStudentRegistrationPersistsProfileAndCanAuthenticate() throws Exception {
        Institution institution=institutions.findAll().get(0);
        Department department=departments.findAll().stream()
                .filter(candidate -> candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String email="student-"+UUID.randomUUID()+"@example.edu";
        String rawPassword="TestingPassword-25";

        mockMvc.perform(post("/register/student")
                        .with(csrf())
                        .param("fullName","Registration Test")
                        .param("email",email)
                        .param("password",rawPassword)
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString())
                        .param("course","B.E. CSE")
                        .param("phone","+919876543210"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        User savedUser=users.findByEmailIgnoreCase(email).orElseThrow();
        StudentProfile savedProfile=profiles.findByUser(savedUser).orElseThrow();
        assertEquals(institution.getId(),savedUser.getInstitution().getId());
        assertEquals(institution.getId(),savedProfile.getInstitution().getId());
        assertEquals(department.getId(),savedProfile.getDepartment().getId());
        assertEquals("B.E. CSE",savedProfile.getCourse());
        assertNotEquals(rawPassword,savedUser.getPassword());
        assertTrue(passwordEncoder.matches(rawPassword,savedUser.getPassword()));

        var authenticated=userDetailsService.loadUserByUsername(email.toUpperCase());
        assertEquals(email,authenticated.getUsername());
        assertTrue(passwordEncoder.matches(rawPassword,authenticated.getPassword()));

        mockMvc.perform(post("/login")
                        .param("username",email.toUpperCase())
                        .param("password",rawPassword)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void invalidDepartmentInstitutionPairReturnsFormErrorWithoutCreatingUser() throws Exception {
        var institutionsList=institutions.findAll();
        Institution institution=institutionsList.get(0);
        Department foreignDepartment=departments.findAll().stream()
                .filter(candidate -> !candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String email="invalid-"+UUID.randomUUID()+"@example.edu";

        mockMvc.perform(post("/register/student")
                        .with(csrf())
                        .param("fullName","Invalid Association")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",foreignDepartment.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("register-student"))
                .andExpect(model().attributeHasErrors("registrationForm"));

        assertTrue(users.findByEmailIgnoreCase(email).isEmpty());
    }

    @Test
    void duplicateEmailReturnsFormErrorAndDoesNotCreateAnotherProfile() throws Exception {
        Institution institution=institutions.findAll().get(0);
        Department department=departments.findAll().stream()
                .filter(candidate -> candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String email="duplicate-"+UUID.randomUUID()+"@example.edu";
        submitStudent(email,institution,department);
        long countBefore=users.count();

        mockMvc.perform(post("/register/student")
                        .with(csrf())
                        .param("fullName","Duplicate Account")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("register-student"))
                .andExpect(model().attributeHasErrors("registrationForm"));

        assertEquals(countBefore,users.count());
        assertTrue(profiles.findByUser(users.findByEmailIgnoreCase(email).orElseThrow()).isPresent());
    }

    @Test
    void organizerRegistrationRemainsAvailable() throws Exception {
        Institution institution=institutions.findAll().get(0);
        Department department=departments.findAll().stream()
                .filter(candidate -> candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String email="organizer-"+UUID.randomUUID()+"@example.edu";

        mockMvc.perform(post("/register/organizer")
                        .with(csrf())
                        .param("fullName","Organizer Registration Test")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        User user=users.findByEmailIgnoreCase(email).orElseThrow();
        assertTrue(organizerProfiles.findByUser(user).isPresent());
        assertTrue(passwordEncoder.matches("TestingPassword-25",user.getPassword()));
    }

    private void submitStudent(String email,Institution institution,Department department) throws Exception {
        mockMvc.perform(post("/register/student")
                        .with(csrf())
                        .param("fullName","Registration Test")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString()))
                .andExpect(status().is3xxRedirection());
    }
}
