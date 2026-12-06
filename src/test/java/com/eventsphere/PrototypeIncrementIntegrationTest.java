package com.eventsphere;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.EventEligibilityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PrototypeIncrementIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @Autowired private InstitutionRepository institutions;
    @Autowired private EventRepository events;
    @Autowired private EventCategoryRepository categories;
    @Autowired private TeamRepository teams;
    @Autowired private TeamMemberRepository teamMembers;
    @Autowired private TeamInvitationRepository teamInvitations;
    @Autowired private RegistrationRepository registrations;
    @Autowired private AttendanceRepository attendances;
    @Autowired private WinnerRepository winners;
    @Autowired private CertificateRepository certificates;
    @Autowired private AuditLogRepository auditLogs;
    @Autowired private OrganizerProfileRepository organizerProfiles;
    @Autowired private RoleRepository roles;
    @Autowired private NotificationRepository notifications;
    @Autowired private StudentProfileRepository studentProfiles;
    @Autowired private EventEligibilityService eventEligibility;

    @Test
    void teamInvitationsCanBeAcceptedOrRejectedAndEnforceEventEligibility() throws Exception {
        User leader=users.findByEmail("student1@eventsphere.edu").orElseThrow();
        User invitedStudent=users.findByEmail("student2@eventsphere.edu").orElseThrow();
        User secondLeader=users.findByEmail("student3@eventsphere.edu").orElseThrow();
        User rejectedStudent=users.findByEmail("student4@eventsphere.edu").orElseThrow();
        User outsideStudent=users.findByEmail("student11@eventsphere.edu").orElseThrow();
        Event teamEvent=createEvent("Team invite "+UUID.randomUUID(),users.findByEmail(
                "organizer1@eventsphere.edu").orElseThrow(),leader.getInstitution(),EventLevel.INTRA_COLLEGE,
                ParticipationType.TEAM);

        mockMvc.perform(post("/student/teams").with(student(leader))
                        .param("eventId",teamEvent.getId().toString())
                        .param("name","CSRF protected team"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/student/teams").with(csrf())
                        .with(student(leader))
                        .param("eventId",teamEvent.getId().toString())
                        .param("name","First invitation team"))
                .andExpect(status().is3xxRedirection());
        Team firstTeam=teams.findByLeader(leader).stream()
                .filter(team -> team.getEvent().getId().equals(teamEvent.getId()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/student/teams/"+firstTeam.getId()+"/invitations").with(csrf())
                        .with(student(leader))
                        .param("inviteeEmail",invitedStudent.getEmail()))
                .andExpect(status().is3xxRedirection());
        TeamInvitation acceptedInvitation=teamInvitations.findByTeamAndInvitee(firstTeam,invitedStudent).orElseThrow();
        mockMvc.perform(post("/student/team-invitations/"+acceptedInvitation.getId()+"/accept").with(csrf())
                        .with(student(invitedStudent)))
                .andExpect(status().is3xxRedirection());
        assertEquals(TeamInvitationStatus.ACCEPTED,
                teamInvitations.findById(acceptedInvitation.getId()).orElseThrow().getStatus());
        assertTrue(teamMembers.existsByTeamAndUser(firstTeam,invitedStudent));
        mockMvc.perform(get("/student/teams").with(student(invitedStudent)))
                .andExpect(status().isOk())
                .andExpect(view().name("teams"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Teams you have joined")));
        mockMvc.perform(post("/student/teams/"+firstTeam.getId()+"/invitations").with(csrf())
                        .with(student(leader))
                        .param("inviteeEmail",invitedStudent.getEmail()))
                .andExpect(status().isBadRequest());
        assertEquals(2,teamMembers.countByTeam(firstTeam));

        mockMvc.perform(post("/student/teams/"+firstTeam.getId()+"/invitations").with(csrf())
                        .with(student(leader))
                        .param("inviteeEmail",outsideStudent.getEmail()))
                .andExpect(status().isBadRequest());
        assertTrue(teamInvitations.findByTeamAndInvitee(firstTeam,outsideStudent).isEmpty());

        mockMvc.perform(post("/student/teams").with(csrf())
                        .with(student(secondLeader))
                        .param("eventId",teamEvent.getId().toString())
                        .param("name","Second invitation team"))
                .andExpect(status().is3xxRedirection());
        Team secondTeam=teams.findByLeader(secondLeader).stream()
                .filter(team -> team.getEvent().getId().equals(teamEvent.getId()))
                .findFirst().orElseThrow();
        mockMvc.perform(post("/student/teams/"+secondTeam.getId()+"/invitations").with(csrf())
                        .with(student(secondLeader))
                        .param("inviteeEmail",rejectedStudent.getEmail()))
                .andExpect(status().is3xxRedirection());
        TeamInvitation rejectedInvitation=teamInvitations.findByTeamAndInvitee(secondTeam,rejectedStudent).orElseThrow();
        mockMvc.perform(post("/student/team-invitations/"+rejectedInvitation.getId()+"/reject").with(csrf())
                        .with(student(rejectedStudent)))
                .andExpect(status().is3xxRedirection());
        assertEquals(TeamInvitationStatus.REJECTED,
                teamInvitations.findById(rejectedInvitation.getId()).orElseThrow().getStatus());
        assertFalse(teamMembers.existsByTeamAndUser(secondTeam,rejectedStudent));
    }

    @Test
    void timeMachineCsvContainsOnlyTheSignedInStudentsHistory() throws Exception {
        User student=users.findByEmail("student1@eventsphere.edu").orElseThrow();
        User otherStudent=users.findByEmail("student2@eventsphere.edu").orElseThrow();
        User organizer=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        Event ownEvent=createEvent("My Time Machine "+UUID.randomUUID(),organizer,student.getInstitution(),
                EventLevel.INTRA_COLLEGE,ParticipationType.INDIVIDUAL);
        Event otherEvent=createEvent("Private Other Event "+UUID.randomUUID(),organizer,otherStudent.getInstitution(),
                EventLevel.INTRA_COLLEGE,ParticipationType.INDIVIDUAL);
        Registration ownRegistration=registration(ownEvent,student);
        Registration otherRegistration=registration(otherEvent,otherStudent);
        registrations.save(ownRegistration);
        registrations.save(otherRegistration);

        Attendance ownAttendance=new Attendance();
        ownAttendance.setEvent(ownEvent);
        ownAttendance.setStudent(student);
        ownAttendance.setPresent(true);
        attendances.save(ownAttendance);
        Winner ownWinner=new Winner();
        ownWinner.setEvent(ownEvent);
        ownWinner.setStudent(student);
        ownWinner.setPlace("First place");
        winners.save(ownWinner);
        Certificate ownCertificate=new Certificate();
        ownCertificate.setReference("CERT-TIMEMACHINE-"+UUID.randomUUID());
        ownCertificate.setEvent(ownEvent);
        ownCertificate.setStudent(student);
        ownCertificate.setType("Participation");
        certificates.save(ownCertificate);

        MockHttpServletResponse response=mockMvc.perform(get("/student/timeline/export.csv")
                        .with(student(student)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/csv")))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"eventsphere-time-machine.csv\""))
                .andReturn().getResponse();
        String csv=response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(csv.contains("date,type,event,details,reference"));
        assertTrue(csv.contains(ownEvent.getName()));
        assertTrue(csv.contains("Attendance"));
        assertTrue(csv.contains("Winner"));
        assertTrue(csv.contains("Certificate"));
        assertFalse(csv.contains(otherEvent.getName()));
        assertFalse(csv.contains(otherRegistration.getReference()));

        mockMvc.perform(get("/student/timeline").with(student(student)))
                .andExpect(status().isOk())
                .andExpect(view().name("timeline"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/student/timeline/export.csv")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Download CSV")));
    }

    @Test
    void approvalAndOrganizerMutationActionsArePersistedInAuditLogs() throws Exception {
        User admin=users.findByEmail("admin@eventsphere.edu").orElseThrow();
        User organizer=users.findByEmail("organizer1@eventsphere.edu").orElseThrow();
        User student=users.findByEmail("student1@eventsphere.edu").orElseThrow();
        Event approvalEvent=createEvent("Approval audit "+UUID.randomUUID(),organizer,organizer.getInstitution(),
                EventLevel.INTRA_COLLEGE,ParticipationType.INDIVIDUAL);
        approvalEvent.setStatus(EventStatus.PENDING_APPROVAL);
        events.save(approvalEvent);
        mockMvc.perform(post("/admin/events/"+approvalEvent.getId()+"/approve").with(csrf())
                        .with(admin(admin)))
                .andExpect(status().is3xxRedirection());
        assertEquals(EventStatus.APPROVED,events.findById(approvalEvent.getId()).orElseThrow().getStatus());
        var eligibleStudentIds=studentProfiles.findAll().stream()
                .filter(profile -> profile.getUser().isActive())
                .filter(profile -> profile.getUser().getRoles().stream()
                        .anyMatch(role -> "STUDENT".equals(role.getName())))
                .filter(profile -> eventEligibility.isEligible(approvalEvent,profile))
                .map(profile -> profile.getUser().getId())
                .collect(java.util.stream.Collectors.toSet());
        var notifiedStudentIds=notifications.findByEvent(approvalEvent).stream()
                .map(notification -> notification.getRecipient().getId())
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(eligibleStudentIds,notifiedStudentIds);
        assertEquals(1,auditLogs.findByActionAndTargetTypeAndTargetId(
                "ADMIN_EVENT_APPROVED","EVENT",approvalEvent.getId()).size());
        mockMvc.perform(post("/admin/events/"+approvalEvent.getId()+"/approve").with(csrf())
                        .with(admin(admin)))
                .andExpect(status().isBadRequest());
        assertEquals(eligibleStudentIds.size(),notifications.findByEvent(approvalEvent).size());

        OrganizerProfile pendingOrganizer=new OrganizerProfile();
        User newOrganizer=new User();
        newOrganizer.setEmail("audit-organizer-"+UUID.randomUUID()+"@example.edu");
        newOrganizer.setPassword(UUID.randomUUID().toString());
        newOrganizer.setFullName("Audit Organizer");
        newOrganizer.setInstitution(organizer.getInstitution());
        newOrganizer.getRoles().add(roles.findByName("ORGANIZER").orElseThrow());
        newOrganizer=users.save(newOrganizer);
        pendingOrganizer.setUser(newOrganizer);
        pendingOrganizer.setInstitution(organizer.getInstitution());
        pendingOrganizer.setApproved(false);
        pendingOrganizer.setRejectionReason("Needs additional information");
        pendingOrganizer=organizerProfiles.save(pendingOrganizer);
        mockMvc.perform(get("/organizer").with(organizer(newOrganizer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin").with(admin(admin)))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-dashboard"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(newOrganizer.getEmail())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Department not assigned")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Previously rejected")));
        mockMvc.perform(post("/admin/organizers/"+pendingOrganizer.getId()+"/approve").with(csrf())
                        .with(admin(admin)))
                .andExpect(status().is3xxRedirection());
        OrganizerProfile approvedOrganizer=organizerProfiles.findById(pendingOrganizer.getId()).orElseThrow();
        assertTrue(approvedOrganizer.isApproved());
        assertTrue(approvedOrganizer.getUser().getRoles().stream()
                .anyMatch(role -> "ORGANIZER".equals(role.getName())));
        assertNull(approvedOrganizer.getRejectionReason());
        mockMvc.perform(get("/organizer").with(organizer(newOrganizer)))
                .andExpect(status().isOk())
                .andExpect(view().name("organizer-dashboard"));
        assertEquals(1,auditLogs.findByActionAndTargetTypeAndTargetId(
                "ADMIN_ORGANIZER_APPROVED","ORGANIZER_PROFILE",pendingOrganizer.getId()).size());

        Event managedEvent=createEvent("Organizer audit "+UUID.randomUUID(),organizer,organizer.getInstitution(),
                EventLevel.INTRA_COLLEGE,ParticipationType.INDIVIDUAL);
        Registration confirmed=registration(managedEvent,student);
        confirmed.setStatus(RegistrationStatus.CONFIRMED);
        registrations.save(confirmed);
        mockMvc.perform(post("/organizer/attendance").with(csrf()).with(organizer(organizer))
                        .param("eventId",managedEvent.getId().toString())
                        .param("studentId",student.getId().toString())
                        .param("present","false"))
                .andExpect(status().is3xxRedirection());
        Attendance attendance=attendances.findByEventAndStudent(managedEvent,student).orElseThrow();
        assertEquals(1,auditLogs.findByActionAndTargetTypeAndTargetId(
                "ORGANIZER_ATTENDANCE_MARKED_ABSENT","ATTENDANCE",attendance.getId()).size());

        mockMvc.perform(post("/organizer/attendance").with(csrf()).with(organizer(organizer))
                        .param("eventId",managedEvent.getId().toString())
                        .param("studentId",student.getId().toString())
                        .param("present","true"))
                .andExpect(status().is3xxRedirection());
        assertEquals(1,auditLogs.findByActionAndTargetTypeAndTargetId(
                "ORGANIZER_ATTENDANCE_MARKED_PRESENT","ATTENDANCE",attendance.getId()).size());
        mockMvc.perform(get("/organizer/events/"+managedEvent.getId()+"/registrations")
                        .with(organizer(organizer)))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"present\" value=\"false\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Declare winner")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Issue certificate")));

        mockMvc.perform(post("/organizer/winners").with(csrf()).with(organizer(organizer))
                        .param("eventId",managedEvent.getId().toString())
                        .param("studentId",student.getId().toString())
                        .param("place","First"))
                .andExpect(status().is3xxRedirection());
        Winner winner=winners.findAll().stream()
                .filter(candidate -> candidate.getEvent().getId().equals(managedEvent.getId()))
                .findFirst().orElseThrow();
        assertEquals(1,auditLogs.findByActionAndTargetTypeAndTargetId(
                "ORGANIZER_WINNER_ISSUED","WINNER",winner.getId()).size());

        mockMvc.perform(post("/organizer/certificates").with(csrf()).with(organizer(organizer))
                        .param("eventId",managedEvent.getId().toString())
                        .param("studentId",student.getId().toString())
                        .param("type","Participation"))
                .andExpect(status().is3xxRedirection());
        Certificate certificate=certificates.findAll().stream()
                .filter(candidate -> candidate.getEvent().getId().equals(managedEvent.getId()))
                .findFirst().orElseThrow();
        assertEquals(1,auditLogs.findByActionAndTargetTypeAndTargetId(
                "ORGANIZER_CERTIFICATE_ISSUED","CERTIFICATE",certificate.getId()).size());

        User noAttendanceStudent=users.findByEmail("student2@eventsphere.edu").orElseThrow();
        Registration notPresent=registration(managedEvent,noAttendanceStudent);
        notPresent.setStatus(RegistrationStatus.CONFIRMED);
        registrations.save(notPresent);
        mockMvc.perform(post("/organizer/winners").with(csrf()).with(organizer(organizer))
                        .param("eventId",managedEvent.getId().toString())
                        .param("studentId",noAttendanceStudent.getId().toString())
                        .param("place","Second"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/organizer/winners").with(csrf()).with(organizer(
                                users.findByEmail("organizer2@eventsphere.edu").orElseThrow()))
                        .param("eventId",managedEvent.getId().toString())
                        .param("studentId",student.getId().toString())
                        .param("place","Second"))
                .andExpect(status().isForbidden());
    }

    @Test
    void institutionAdminCanApproveOnlyProfilesAtTheirInstitution() throws Exception {
        User institutionAdmin=users.findByEmail("institution.admin@nec.example").orElseThrow();
        Institution ownedInstitution=institutionAdmin.getInstitution();
        Institution otherInstitution=institutions.findAll().stream()
                .filter(institution -> !institution.getId().equals(ownedInstitution.getId()))
                .findFirst().orElseThrow();
        OrganizerProfile ownedProfile=createPendingOrganizer(
                "owned-organizer-"+UUID.randomUUID()+"@example.edu",ownedInstitution);
        OrganizerProfile otherProfile=createPendingOrganizer(
                "other-organizer-"+UUID.randomUUID()+"@example.edu",otherInstitution);

        mockMvc.perform(get("/institution").with(institutionAdmin(institutionAdmin)))
                .andExpect(status().isOk())
                .andExpect(view().name("institution-dashboard"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        ownedProfile.getUser().getEmail())))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(otherProfile.getUser().getEmail()))));

        mockMvc.perform(post("/institution/organizers/"+ownedProfile.getId()+"/approve")
                        .with(csrf()).with(institutionAdmin(institutionAdmin)))
                .andExpect(status().is3xxRedirection());
        OrganizerProfile approvedProfile=organizerProfiles.findById(ownedProfile.getId()).orElseThrow();
        assertTrue(approvedProfile.isApproved());
        assertTrue(approvedProfile.getUser().getRoles().stream()
                .anyMatch(role -> "ORGANIZER".equals(role.getName())));

        mockMvc.perform(post("/institution/organizers/"+otherProfile.getId()+"/approve")
                        .with(csrf()).with(institutionAdmin(institutionAdmin)))
                .andExpect(status().isForbidden());
        assertFalse(organizerProfiles.findById(otherProfile.getId()).orElseThrow().isApproved());
    }

    private OrganizerProfile createPendingOrganizer(String email,Institution institution) {
        User organizer=new User();
        organizer.setEmail(email);
        organizer.setPassword(UUID.randomUUID().toString());
        organizer.setFullName("Pending Organizer");
        organizer.setInstitution(institution);
        organizer=users.save(organizer);
        OrganizerProfile profile=new OrganizerProfile();
        profile.setUser(organizer);
        profile.setInstitution(institution);
        profile.setApproved(false);
        return organizerProfiles.save(profile);
    }

    private Event createEvent(String name,User organizer,Institution institution,
                              EventLevel level,ParticipationType participationType) {
        Event event=new Event();
        event.setName(name);
        event.setShortDescription("Prototype integration test");
        event.setFullDescription("Generated for workflow validation.");
        event.setCategory(categories.findAll().get(0));
        event.setLevel(level);
        event.setOrganizingInstitution(institution);
        event.setOrganizer(organizer);
        event.setParticipationType(participationType);
        event.setMinTeamSize(participationType==ParticipationType.TEAM?2:1);
        event.setMaxTeamSize(participationType==ParticipationType.TEAM?4:1);
        event.setCapacity(25);
        event.setRegistrationOpen(LocalDateTime.now().minusDays(1));
        event.setRegistrationClose(LocalDateTime.now().plusDays(2));
        event.setEventDate(LocalDate.now().plusDays(5));
        event.setStartTime(LocalTime.of(9,0));
        event.setEndTime(LocalTime.of(17,0));
        event.setVenue("Test venue");
        event.setCity(institution.getCity());
        event.setState(institution.getState());
        event.setCountry(institution.getCountry());
        event.setStatus(EventStatus.APPROVED);
        return events.save(event);
    }

    private Registration registration(Event event,User student) {
        Registration registration=new Registration();
        registration.setEvent(event);
        registration.setStudent(student);
        registration.setReference("TEST-"+UUID.randomUUID());
        return registration;
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor student(User student) {
        return SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("STUDENT");
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor organizer(User organizer) {
        return SecurityMockMvcRequestPostProcessors.user(organizer.getEmail()).roles("ORGANIZER");
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor admin(User admin) {
        return SecurityMockMvcRequestPostProcessors.user(admin.getEmail()).roles("ADMIN");
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor institutionAdmin(User admin) {
        return SecurityMockMvcRequestPostProcessors.user(admin.getEmail()).roles("INSTITUTION_ADMIN");
    }
}
