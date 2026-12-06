package com.eventsphere;

import com.eventsphere.entity.Department;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.Institution;
import com.eventsphere.entity.StudentProfile;
import com.eventsphere.entity.User;
import com.eventsphere.repository.DepartmentRepository;
import com.eventsphere.repository.EventCategoryRepository;
import com.eventsphere.repository.EventRepository;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    @Autowired private EventCategoryRepository categories;
    @Autowired private EventRepository events;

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
        var profile=organizerProfiles.findByUser(user).orElseThrow();
        assertFalse(profile.isApproved());
        assertEquals(institution.getId(),profile.getInstitution().getId());
        assertEquals(department.getId(),profile.getDepartment().getId());
        assertTrue(user.getRoles().stream().anyMatch(role -> "ORGANIZER".equals(role.getName())));
        assertTrue(passwordEncoder.matches("TestingPassword-25",user.getPassword()));
        assertNotEquals("TestingPassword-25",user.getPassword());
    }

    @Test
    void duplicateOrganizerEmailShowsFormErrorWithoutCreatingAnotherAccount() throws Exception {
        Institution institution=institutions.findAll().get(0);
        Department department=departments.findAll().stream()
                .filter(candidate -> candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String email="organizer-duplicate-"+UUID.randomUUID()+"@example.edu";
        submitOrganizer(email,institution,department);
        long countBefore=users.count();

        mockMvc.perform(post("/register/organizer")
                        .with(csrf())
                        .param("fullName","Duplicate Organizer")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("register-organizer"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "An account with this email already exists.")));

        assertEquals(countBefore,users.count());
    }

    @Test
    void missingAndMismatchedOrganizerFieldsReturnFormErrors() throws Exception {
        Institution institution=institutions.findAll().get(0);
        Department foreignDepartment=departments.findAll().stream()
                .filter(candidate -> !candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String missingDepartmentEmail="organizer-missing-"+UUID.randomUUID()+"@example.edu";

        mockMvc.perform(post("/register/organizer")
                        .with(csrf())
                        .param("fullName","Missing Department")
                        .param("email",missingDepartmentEmail)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("register-organizer"))
                .andExpect(model().attributeHasErrors("registrationForm"));

        String mismatchEmail="organizer-mismatch-"+UUID.randomUUID()+"@example.edu";
        mockMvc.perform(post("/register/organizer")
                        .with(csrf())
                        .param("fullName","Mismatched Department")
                        .param("email",mismatchEmail)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",foreignDepartment.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("register-organizer"))
                .andExpect(model().attributeHasErrors("registrationForm"));

        assertTrue(users.findByEmailIgnoreCase(missingDepartmentEmail).isEmpty());
        assertTrue(users.findByEmailIgnoreCase(mismatchEmail).isEmpty());
    }

    @Test
    void eventFormRendersCategoriesAndEventSubmissionPersistsSelectedCategory() throws Exception {
        assertFalse(categories.findAll().isEmpty());
        var category=categories.findAll().get(0);
        var organizer=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        var institution=organizer.getInstitution();
        String eventName="Category Regression "+UUID.randomUUID();

        mockMvc.perform(get("/organizer/events/new")
                        .with(SecurityMockMvcRequestPostProcessors.user("organizer1@eventsphere.edu")
                                .roles("ORGANIZER")))
                .andExpect(status().isOk())
                .andExpect(view().name("event-form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(category.getName())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"poster\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"brochure\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("enctype=\"multipart/form-data\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"action\" value=\"draft\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"action\" value=\"submit\"")));

        mockMvc.perform(eventSubmission("Missing category " + UUID.randomUUID(), organizer, institution, null, "submit"))
                .andExpect(status().isOk())
                .andExpect(view().name("event-form"))
                .andExpect(model().attribute("error", "Select a valid event category."));

        mockMvc.perform(eventSubmission(eventName, organizer, institution, category.getId().toString(), "submit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/organizer/events/*/success"));

        var saved=events.findByOrganizer(organizer).stream()
                .filter(event -> eventName.equals(event.getName()))
                .findFirst().orElseThrow();
        assertEquals(category.getId(),saved.getCategory().getId());
        assertEquals(EventStatus.PENDING_APPROVAL, saved.getStatus());
        mockMvc.perform(get("/organizer/events/" + saved.getId() + "/success")
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer.getEmail()).roles("ORGANIZER")))
                .andExpect(status().isOk())
                .andExpect(view().name("event-submission-success"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event Submitted Successfully!")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(eventName)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Pending Admin Approval")));
        mockMvc.perform(get("/events/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(category.getName())));
    }

    @Test
    void organizerCanSubmitAnExistingDraftForApproval() throws Exception {
        User organizer=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        Institution institution=organizer.getInstitution();
        var category=categories.findAll().get(0);
        String eventName="Draft submission "+UUID.randomUUID();

        mockMvc.perform(eventSubmission(eventName, organizer, institution, category.getId().toString(), "draft"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizer"));
        Event draft=events.findByOrganizer(organizer).stream()
                .filter(event -> eventName.equals(event.getName()))
                .findFirst().orElseThrow();
        assertEquals(EventStatus.DRAFT,draft.getStatus());

        mockMvc.perform(post("/organizer/events/" + draft.getId() + "/submit")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer.getEmail()).roles("ORGANIZER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/organizer/events/" + draft.getId() + "/success"));
        assertEquals(EventStatus.PENDING_APPROVAL,events.findById(draft.getId()).orElseThrow().getStatus());
    }

    private MockHttpServletRequestBuilder eventSubmission(String name, User organizer,
                                                           Institution institution, String categoryId, String action) {
        MockHttpServletRequestBuilder request=multipart("/organizer/events")
                .file(new MockMultipartFile("poster", "", "application/octet-stream", new byte[0]))
                .file(new MockMultipartFile("brochure", "", "application/octet-stream", new byte[0]))
                .with(csrf())
                .with(SecurityMockMvcRequestPostProcessors.user(organizer.getEmail()).roles("ORGANIZER"))
                .param("name",name)
                .param("shortDescription","Category selection test")
                .param("fullDescription","Event category persistence regression.")
                .param("level","INTRA_COLLEGE")
                .param("institutionId",institution.getId().toString())
                .param("participationType","INDIVIDUAL")
                .param("minTeamSize","1")
                .param("maxTeamSize","1")
                .param("capacity","50")
                .param("registrationClose",LocalDateTime.now().plusDays(2).withNano(0).toString())
                .param("eventDate",LocalDate.now().plusDays(5).toString())
                .param("startTime",LocalTime.of(9,0).toString())
                .param("endTime",LocalTime.of(17,0).toString())
                .param("venue","Test Hall")
                .param("city","Bengaluru")
                .param("state","Karnataka")
                .param("country","India")
                .param("online","false")
                .param("registrationFee","0")
                .param("rules","Test rules")
                .param("action",action);
        return categoryId == null ? request : request.param("categoryId", categoryId);
    }

    private void submitOrganizer(String email,Institution institution,Department department) throws Exception {
        mockMvc.perform(post("/register/organizer")
                        .with(csrf())
                        .param("fullName","Organizer Registration Test")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString()))
                .andExpect(status().is3xxRedirection());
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
