package com.eventsphere;

import com.eventsphere.entity.Department;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.Institution;
import com.eventsphere.entity.StudentProfile;
import com.eventsphere.entity.User;
import com.eventsphere.entity.Mission;
import com.eventsphere.entity.MissionCompletion;
import com.eventsphere.entity.HeroNomination;
import com.eventsphere.entity.Team;
import com.eventsphere.entity.Certificate;
import com.eventsphere.entity.NominationStatus;
import com.eventsphere.entity.CompletionStatus;
import com.eventsphere.entity.Registration;
import com.eventsphere.entity.RegistrationStatus;
import com.eventsphere.repository.MissionRepository;
import com.eventsphere.repository.MissionCompletionRepository;
import com.eventsphere.repository.HeroNominationRepository;
import com.eventsphere.repository.TeamRepository;
import com.eventsphere.repository.CertificateRepository;
import com.eventsphere.repository.RegistrationRepository;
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
import java.util.List;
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
    @Autowired private MissionRepository missions;
    @Autowired private MissionCompletionRepository completions;
    @Autowired private HeroNominationRepository heroes;
    @Autowired private TeamRepository teams;
    @Autowired private CertificateRepository certificates;
    @Autowired private RegistrationRepository registrations;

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
                        .param("departmentId",department.getId().toString())
                        .param("phone","+919876543210")
                        .param("applicationReason","I want to organize inclusive technical events."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        User user=users.findByEmailIgnoreCase(email).orElseThrow();
        var profile=organizerProfiles.findByUser(user).orElseThrow();
        assertFalse(profile.isApproved());
        assertEquals("I want to organize inclusive technical events.",profile.getApplicationReason());
        assertEquals("+919876543210",user.getPhone());
        assertEquals(institution.getId(),profile.getInstitution().getId());
        assertEquals(department.getId(),profile.getDepartment().getId());
        assertFalse(user.getRoles().stream().anyMatch(role -> "ORGANIZER".equals(role.getName())));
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
                        .param("departmentId",department.getId().toString())
                        .param("phone","+919876543210")
                        .param("applicationReason","I want to organize campus events."))
                .andExpect(status().isOk())
                .andExpect(view().name("register-organizer"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "An account with this email already exists.")));

        assertEquals(countBefore,users.count());
    }

    @Test
    void organizerReceivesRoleOnlyAfterAdminApproval() throws Exception {
        Institution institution=institutions.findAll().get(0);
        Department department=departments.findAll().stream()
                .filter(candidate -> candidate.getInstitution().getId().equals(institution.getId()))
                .findFirst().orElseThrow();
        String email="organizer-approval-"+UUID.randomUUID()+"@example.edu";
        submitOrganizer(email,institution,department);
        User applicant=users.findByEmailIgnoreCase(email).orElseThrow();
        var profile=organizerProfiles.findByUser(applicant).orElseThrow();
        User admin=users.findAll().stream()
                .filter(candidate -> candidate.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getName())))
                .findFirst().orElseThrow();

        assertFalse(profile.isApproved());
        assertFalse(applicant.getRoles().stream().anyMatch(role -> "ORGANIZER".equals(role.getName())));
        mockMvc.perform(get("/admin").with(SecurityMockMvcRequestPostProcessors.user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-dashboard"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Organizer applications requiring review")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(email)));
        mockMvc.perform(post("/admin/organizers/"+profile.getId()+"/approve")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));

        var approved=organizerProfiles.findById(profile.getId()).orElseThrow();
        var authenticated=userDetailsService.loadUserByUsername(email);
        assertTrue(approved.isApproved());
        assertTrue(authenticated.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ORGANIZER".equals(authority.getAuthority())));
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
                .andExpect(content().string(org.hamcrest.Matchers.containsString("YOUR EVENT APPLICATION HAS BEEN SUBMITTED!")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(eventName)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PENDING_APPROVAL")));
        mockMvc.perform(get("/events/" + saved.getId()))
                .andExpect(status().isNotFound());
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

    @Test
    void studentFeaturePagesRenderOnlyTheSignedInStudentsPrivateRecords() throws Exception {
        User student1=users.findByEmail("student1@eventsphere.edu").orElseThrow();
        User student2=users.findByEmail("student2@eventsphere.edu").orElseThrow();
        Mission openMission=missions.findAvailableAt(java.time.Instant.now()).get(0);

        MissionCompletion otherCompletion=new MissionCompletion();
        otherCompletion.setMission(openMission);
        otherCompletion.setStudent(student2);
        otherCompletion.setEvidence("private evidence");
        completions.save(otherCompletion);

        HeroNomination otherNomination=new HeroNomination();
        otherNomination.setNominator(student2);
        otherNomination.setNominee(student1);
        otherNomination.setReason("Private nomination");
        otherNomination.setStatus(NominationStatus.PENDING);
        heroes.save(otherNomination);

        Team otherTeam=new Team();
        otherTeam.setName("Another student's team");
        otherTeam.setEvent(events.findByStatus(EventStatus.APPROVED).stream()
                .filter(event -> event.getParticipationType()==com.eventsphere.entity.ParticipationType.TEAM)
                .findFirst().orElseThrow());
        otherTeam.setLeader(student2);
        teams.save(otherTeam);

        Certificate otherCertificate=new Certificate();
        otherCertificate.setReference("CERT-PRIVACY-"+UUID.randomUUID());
        otherCertificate.setEvent(otherTeam.getEvent());
        otherCertificate.setStudent(student2);
        otherCertificate.setType("Attendance");
        certificates.save(otherCertificate);

        var student=org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user(student1.getEmail()).roles("STUDENT");
        mockMvc.perform(get("/student/missions").with(student))
                .andExpect(status().isOk())
                .andExpect(view().name("missions"))
                .andExpect(model().attribute("completions", org.hamcrest.Matchers.empty()));
        mockMvc.perform(get("/student/heroes").with(student))
                .andExpect(status().isOk())
                .andExpect(view().name("heroes"))
                .andExpect(model().attribute("nominations", org.hamcrest.Matchers.empty()));
        mockMvc.perform(get("/student/teams").with(student))
                .andExpect(status().isOk())
                .andExpect(view().name("teams"))
                .andExpect(model().attribute("teams", org.hamcrest.Matchers.empty()));
        var timeline=mockMvc.perform(get("/student/timeline").with(student))
                .andExpect(status().isOk())
                .andExpect(view().name("timeline"))
                .andReturn();
        Object visibleCertificates=timeline.getModelAndView().getModel().get("certificates");
        assertTrue(visibleCertificates instanceof List<?> certificateList
                && certificateList.stream().allMatch(certificate ->
                        certificate instanceof Certificate visible
                                && visible.getStudent().getId().equals(student1.getId())));
        mockMvc.perform(get("/student").with(student))
                .andExpect(status().isOk())
                .andExpect(view().name("student-dashboard"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Event DNA recommendations")));
    }

    @Test
    void crowdPulseIsAvailableOnlyToTheOwningOrganizer() throws Exception {
        User organizer1=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        User organizer2=users.findByEmail("organizer2@eventsphere.edu").orElseThrow();
        Event event1=events.findByOrganizer(organizer1).get(0);
        Event event2=events.findByOrganizer(organizer2).get(0);

        mockMvc.perform(get("/organizer/events/"+event1.getId()+"/analytics")
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer1.getEmail()).roles("ORGANIZER")))
                .andExpect(status().isOk())
                .andExpect(view().name("crowd-pulse"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("CrowdPulse")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("registrationTrend")));
        mockMvc.perform(get("/organizer/events/"+event2.getId()+"/analytics")
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer1.getEmail()).roles("ORGANIZER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidMissionEvidenceGetsAUserFacingBadRequest() throws Exception {
        User student=users.findByEmail("student1@eventsphere.edu").orElseThrow();
        Mission mission=missions.findAvailableAt(java.time.Instant.now()).get(0);

        mockMvc.perform(post("/student/missions/"+mission.getId()+"/submit")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("STUDENT"))
                        .param("evidence","   "))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error/400"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Evidence must contain 1 to 5000 characters")));
    }

    @Test
    void certificateDownloadIsAvailableOnlyToItsRecipient() throws Exception {
        User recipient=users.findByEmail("student1@eventsphere.edu").orElseThrow();
        User otherStudent=users.findByEmail("student2@eventsphere.edu").orElseThrow();
        Certificate certificate=new Certificate();
        certificate.setReference("CERT-DOWNLOAD-"+UUID.randomUUID());
        certificate.setEvent(events.findByStatus(EventStatus.APPROVED).get(0));
        certificate.setStudent(recipient);
        certificate.setType("Attendance");
        certificates.save(certificate);

        mockMvc.perform(get("/student/certificates/"+certificate.getReference()+"/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(recipient.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("certificate-download"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment; filename=EventSphere-Certificate-")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(recipient.getFullName())));
        mockMvc.perform(get("/student/certificates/"+certificate.getReference()+"/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(otherStudent.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void missionSubmissionRequiresOpenMissionAndCannotBeDuplicated() throws Exception {
        User student=users.findByEmail("student5@eventsphere.edu").orElseThrow();
        Mission mission=missions.findAvailableAt(java.time.Instant.now()).get(0);

        mockMvc.perform(post("/student/missions/"+mission.getId()+"/submit")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("STUDENT"))
                        .param("evidence","Completed the campus activity and documented results."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/missions"));
        MissionCompletion saved=completions.findByMissionAndStudent(mission,student).orElseThrow();
        assertEquals(CompletionStatus.PENDING,saved.getStatus());

        mockMvc.perform(post("/student/missions/"+mission.getId()+"/submit")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("STUDENT"))
                        .param("evidence","Duplicate attempt"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error/400"));

        Mission expired=new Mission();
        expired.setTitle("Expired mission");
        expired.setDescription("No longer open");
        expired.setXpReward(10);
        expired.setDeadline(java.time.Instant.now().minusSeconds(10));
        expired.setOrganizer(users.findByEmail("organizer1@eventsphere.edu").orElseThrow());
        expired.setPublished(true);
        expired=missions.save(expired);
        mockMvc.perform(post("/student/missions/"+expired.getId()+"/submit")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("STUDENT"))
                        .param("evidence","Late attempt"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error/400"));
        assertTrue(completions.findByMissionAndStudent(expired,student).isEmpty());
    }

    @Test
    void organizerReviewIsScopedAndAwardsMissionXpOnlyAfterApproval() throws Exception {
        User organizer1=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        User organizer2=users.findByEmail("organizer2@eventsphere.edu").orElseThrow();
        User student=users.findByEmail("student6@eventsphere.edu").orElseThrow();
        Mission mission=missions.findByOrganizer(organizer1).get(0);
        MissionCompletion completion=new MissionCompletion();
        completion.setMission(mission);
        completion.setStudent(student);
        completion.setEvidence("Evidence awaiting review");
        completion=completions.save(completion);
        int xpBefore=profiles.findByUser(student).orElseThrow().getXp();

        mockMvc.perform(post("/organizer/missions/"+mission.getId()+"/completions/"+completion.getId()+"/approve")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer2.getEmail()).roles("ORGANIZER")))
                .andExpect(status().isForbidden());
        assertEquals(CompletionStatus.PENDING,completions.findById(completion.getId()).orElseThrow().getStatus());
        assertEquals(xpBefore,profiles.findByUser(student).orElseThrow().getXp());

        mockMvc.perform(post("/organizer/missions/"+mission.getId()+"/completions/"+completion.getId()+"/approve")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer1.getEmail()).roles("ORGANIZER")))
                .andExpect(status().is3xxRedirection());
        assertEquals(CompletionStatus.APPROVED,completions.findById(completion.getId()).orElseThrow().getStatus());
        assertEquals(xpBefore+mission.getXpReward(),profiles.findByUser(student).orElseThrow().getXp());

        mockMvc.perform(get("/organizer").with(SecurityMockMvcRequestPostProcessors
                        .user(organizer1.getEmail()).roles("ORGANIZER")))
                .andExpect(status().isOk())
                .andExpect(view().name("organizer-dashboard"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hidden Hero nominations")));
    }

    @Test
    void organizerCannotApproveWaitlistedRegistrationIntoAvailableCapacity() throws Exception {
        User organizer=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        User student=users.findByEmail("student7@eventsphere.edu").orElseThrow();
        Event event=events.findByOrganizer(organizer).get(0);
        Registration waitlisted=new Registration();
        waitlisted.setEvent(event);
        waitlisted.setStudent(student);
        waitlisted.setReference("WAITLIST-TEST-"+UUID.randomUUID());
        waitlisted.setStatus(RegistrationStatus.WAITLISTED);
        waitlisted=registrations.save(waitlisted);

        mockMvc.perform(post("/organizer/registrations/"+waitlisted.getId()+"/approve")
                        .with(csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(organizer.getEmail()).roles("ORGANIZER")))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error/400"));
        assertEquals(RegistrationStatus.WAITLISTED,
                registrations.findById(waitlisted.getId()).orElseThrow().getStatus());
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
                        .param("departmentId",department.getId().toString())
                        .param("phone","+919876543210")
                        .param("applicationReason","I want to organize campus events."))
                .andExpect(status().is3xxRedirection());
    }

    private void submitStudent(String email,Institution institution,Department department) throws Exception {
        mockMvc.perform(post("/register/student")
                        .with(csrf())
                        .param("fullName","Registration Test")
                        .param("email",email)
                        .param("password","TestingPassword-25")
                        .param("institutionId",institution.getId().toString())
                        .param("departmentId",department.getId().toString())
                        .param("phone","+919876543210"))
                .andExpect(status().is3xxRedirection());
    }
}
