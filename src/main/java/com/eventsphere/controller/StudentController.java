package com.eventsphere.controller;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.XPService;
import com.eventsphere.service.OwnershipService;
import com.eventsphere.service.RegistrationService;
import com.eventsphere.service.EventEligibilityService;
import com.eventsphere.service.EventRecommendationService;
import com.eventsphere.service.CampusXPService;
import com.eventsphere.service.CertificateQrService;
import com.eventsphere.service.EventQrPassService;
import com.eventsphere.entity.TeamInvitationStatus;
import com.eventsphere.repository.TeamInvitationRepository;
import com.eventsphere.repository.AttendanceRepository;
import com.eventsphere.repository.WinnerRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.Instant;
import java.util.*;

@Controller @RequestMapping("/student")
public class StudentController {
    private final UserRepository users; private final StudentProfileRepository profiles; private final EventRepository events;
    private final RegistrationRepository registrations; private final NotificationRepository notifications;
    private final XPTransactionRepository xp; private final MissionRepository missions;
    private final MissionCompletionRepository completions; private final HeroNominationRepository heroes;
    private final CertificateRepository certificates; private final TeamRepository teams; private final TeamMemberRepository teamMembers;
    private final TeamInvitationRepository teamInvitations;
    private final AttendanceRepository attendance;
    private final WinnerRepository winners;
    private final InstitutionRepository institutions; private final DepartmentRepository departments;
    private final XPService xpService;
    private final OwnershipService ownership;
    private final RegistrationService registrationService;
    private final EventEligibilityService eligibility;
    private final EventRecommendationService recommendations;
    private final CampusXPService campusXP;
    private final CertificateQrService certificateQr;
    private final EventQrPassService qrPasses;
    public StudentController(UserRepository users, StudentProfileRepository profiles, EventRepository events,
            RegistrationRepository registrations, NotificationRepository notifications, XPTransactionRepository xp,
            MissionRepository missions, MissionCompletionRepository completions, HeroNominationRepository heroes,
            CertificateRepository certificates, TeamRepository teams, TeamMemberRepository teamMembers,
            TeamInvitationRepository teamInvitations, AttendanceRepository attendance, WinnerRepository winners,
            InstitutionRepository institutions, DepartmentRepository departments,             XPService xpService,
            OwnershipService ownership,
            RegistrationService registrationService, EventEligibilityService eligibility,
            EventRecommendationService recommendations, CampusXPService campusXP, CertificateQrService certificateQr, EventQrPassService qrPasses) {
        this.users=users; this.profiles=profiles; this.events=events; this.registrations=registrations;
        this.notifications=notifications; this.xp=xp; this.missions=missions; this.completions=completions;
        this.heroes=heroes; this.certificates=certificates; this.teams=teams; this.teamMembers=teamMembers;
        this.teamInvitations=teamInvitations; this.attendance=attendance; this.winners=winners;
        this.institutions=institutions; this.departments=departments; this.xpService=xpService;
        this.ownership=ownership; this.registrationService=registrationService;
        this.eligibility=eligibility;
        this.recommendations=recommendations;
        this.campusXP=campusXP;
        this.certificateQr=certificateQr;
        this.qrPasses=qrPasses;
    }
    private User user(UserDetails d){return users.findByEmail(d.getUsername()).orElseThrow();}
    static java.util.List<EventStatus> publicEventStatuses(){
        return java.util.List.of(EventStatus.APPROVED,EventStatus.PUBLISHED,EventStatus.REGISTRATION_OPEN,EventStatus.REGISTRATION_CLOSED);
    }
    @GetMapping @Transactional(readOnly=true)
    public String dashboard(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d); StudentProfile p=profiles.findByUser(u).orElse(null);
        m.addAttribute("student",u);m.addAttribute("profile",p);m.addAttribute("registrations",registrations.findByStudent(u));
        m.addAttribute("notifications",notifications.findByRecipientOrderByCreatedAtDesc(u));
        m.addAttribute("certificateCount",certificates.findByStudentOrderByIssuedAtDesc(u).size());
        m.addAttribute("recommended",recommendations.recommend(events.findByStatusIn(publicEventStatuses()),p,4));
        return "student-dashboard";
    }
    @GetMapping("/registrations") public String registrations(@AuthenticationPrincipal UserDetails d,Model m){
        var mine=registrations.findByStudent(user(d));
        m.addAttribute("registrations",mine);
        Map<String,String> passes=new HashMap<>();
        mine.stream()
            .filter(r -> r.getStatus()==RegistrationStatus.CONFIRMED || r.getStatus()==RegistrationStatus.APPROVED)
            .forEach(r -> passes.put(r.getReference(), qrPasses.passQrDataUri(r.getReference())));
        m.addAttribute("qrPasses",passes);
        return "registrations";
    }
    @GetMapping("/profile") public String profile(@AuthenticationPrincipal UserDetails d,Model m){
        m.addAttribute("profile",profiles.findByUser(user(d)).orElse(null));m.addAttribute("institutions",institutions.findAll());m.addAttribute("departments",departments.findAll());return "student-profile";
    }
    @PostMapping("/profile")
    public String saveProfile(@AuthenticationPrincipal UserDetails d,@RequestParam Long institutionId,@RequestParam Long departmentId,
            @RequestParam Integer academicYear,@RequestParam String interests,@RequestParam String technicalSkills,
            @RequestParam String nonTechnicalSkills,@RequestParam String preferredCategories,@RequestParam String preferredParticipationType,
            @RequestParam(defaultValue="false") boolean publicProfile){
        StudentProfile p=profiles.findByUser(user(d)).orElseThrow();
        ownership.requireStudentProfileOwner(user(d),p);
        Institution institution=institutions.findById(institutionId).orElseThrow();
        Department department=departments.findById(departmentId).orElseThrow();
        if(department.getInstitution()==null || !institution.getId().equals(department.getInstitution().getId()))
            throw new IllegalArgumentException("Department does not belong to the selected institution");
        p.setInstitution(institution);p.setDepartment(department);
        p.setAcademicYear(academicYear);p.setInterests(interests);p.setTechnicalSkills(technicalSkills);p.setNonTechnicalSkills(nonTechnicalSkills);
        p.setPreferredCategories(preferredCategories);p.setPreferredParticipationType(preferredParticipationType);p.setPublicProfile(publicProfile);profiles.save(p);return "redirect:/student/profile";
    }
    @GetMapping("/xp") public String xp(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);
        StudentProfile profile=profiles.findByUser(u).orElse(null);
        m.addAttribute("xp",xp.findByStudent(u));
        m.addAttribute("profile",profile);
        m.addAttribute("progress",campusXP.progress(profile==null?0:profile.getXp()));
        return "campus-xp";
    }
    @GetMapping("/missions") public String missions(@AuthenticationPrincipal UserDetails d,Model m){
        User student=user(d);
        m.addAttribute("missions",missions.findAvailableAt(Instant.now()));
        m.addAttribute("completions",completions.findByStudentOrderBySubmittedAtDesc(student));
        return "missions";
    }
    @PostMapping("/missions/{id}/submit")
    public String submitMission(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,@RequestParam String evidence){
        User student=user(d);
        StudentProfile profile=profiles.findByUser(student)
                .orElseThrow(() -> new IllegalArgumentException("Student profile is required"));
        Mission mission=missions.findById(id).orElseThrow();
        if(!mission.isPublished()) throw new IllegalArgumentException("Mission is not available");
        if(mission.getDeadline()!=null && !mission.getDeadline().isAfter(Instant.now()))
            throw new IllegalArgumentException("Mission deadline has passed");
        if(evidence==null || evidence.isBlank() || evidence.length()>5000)
            throw new IllegalArgumentException("Evidence must contain 1 to 5000 characters");

        MissionCompletion completion=completions.findByMissionAndStudent(mission,student).orElse(null);
        if(completion!=null && completion.getStatus()!=CompletionStatus.REJECTED)
            throw new IllegalArgumentException("A submission already exists for this mission");
        if(completion==null) completion=new MissionCompletion();
        completion.setMission(mission);
        completion.setStudent(student);
        completion.setEvidence(evidence.trim());
        completion.setStatus(CompletionStatus.PENDING);
        completion.setReviewComment(null);
        completion.setSubmittedAt(Instant.now());
        completions.save(completion);
        return "redirect:/student/missions";
    }
    @GetMapping("/heroes") public String heroes(@AuthenticationPrincipal UserDetails d,Model m){
        User student=user(d);
        StudentProfile profile=profiles.findByUser(student)
                .orElseThrow(() -> new IllegalArgumentException("Student profile is required"));
        List<User> eligibleStudents=profiles.findByInstitution(profile.getInstitution()).stream()
                .map(StudentProfile::getUser)
                .filter(candidate -> candidate.isActive() && !candidate.getId().equals(student.getId()))
                .filter(candidate -> candidate.getRoles().stream().anyMatch(role -> "STUDENT".equals(role.getName())))
                .toList();
        m.addAttribute("nominations",heroes.findByNominatorOrderByCreatedAtDesc(student));
        m.addAttribute("students",eligibleStudents);
        return "heroes";
    }
    @PostMapping("/heroes")
    public String nominate(@AuthenticationPrincipal UserDetails d,@RequestParam Long nomineeId,@RequestParam String reason){
        User nominator=user(d);
        StudentProfile profile=profiles.findByUser(nominator)
                .orElseThrow(() -> new IllegalArgumentException("Student profile is required"));
        User nominee=users.findById(nomineeId).orElseThrow();
        boolean isStudent=nominee.getRoles().stream().anyMatch(role -> "STUDENT".equals(role.getName()));
        if(nominator.getId().equals(nominee.getId()))
            throw new IllegalArgumentException("Self-nomination is not allowed");
        StudentProfile nomineeProfile=profiles.findByUser(nominee)
                .orElseThrow(() -> new IllegalArgumentException("Nominee must have a student profile"));
        if(!isStudent || !nominee.isActive()
                || !profile.getInstitution().getId().equals(nomineeProfile.getInstitution().getId()))
            throw new IllegalArgumentException("Choose an active student from your institution");
        if(reason==null || reason.isBlank() || reason.length()>3000)
            throw new IllegalArgumentException("Nomination reason must contain 1 to 3000 characters");
        if(heroes.existsByNominatorAndNominee(nominator,nominee))
            throw new IllegalArgumentException("You have already nominated this student");
        HeroNomination nomination=new HeroNomination();
        nomination.setNominator(nominator);
        nomination.setNominee(nominee);
        nomination.setReason(reason.trim());
        heroes.save(nomination);
        return "redirect:/student/heroes";
    }
    @GetMapping("/timeline") public String timeline(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);m.addAttribute("registrations",registrations.findByStudent(u));m.addAttribute("xp",xp.findByStudent(u));
        m.addAttribute("certificates",certificates.findByStudentOrderByIssuedAtDesc(u));
        m.addAttribute("attendance",attendance.findByStudent(u));m.addAttribute("winners",winners.findByStudent(u));
        return "timeline";
    }
    @GetMapping(value="/timeline/export.csv", produces="text/csv")
    public void exportTimeline(@AuthenticationPrincipal UserDetails d, HttpServletResponse response) throws IOException {
        User student=user(d);
        List<TimeMachineEntry> entries=new ArrayList<>();
        registrations.findByStudent(student).forEach(registration -> entries.add(new TimeMachineEntry(
                registration.getCreatedAt(), "Registration", registration.getEvent().getName(),
                registration.getStatus().name(), registration.getReference())));
        xp.findByStudent(student).forEach(transaction -> entries.add(new TimeMachineEntry(
                transaction.getCreatedAt(), "XP", "", transaction.getReason(), Integer.toString(transaction.getXp()))));
        attendance.findByStudent(student).forEach(record -> entries.add(new TimeMachineEntry(
                record.getMarkedAt(), "Attendance", record.getEvent().getName(),
                record.isPresent() ? "Present" : "Absent", "")));
        winners.findByStudent(student).forEach(winner -> entries.add(new TimeMachineEntry(
                winner.getEvent().getEventDate() == null ? Instant.EPOCH
                        : winner.getEvent().getEventDate().atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant(),
                "Winner", winner.getEvent().getName(), winner.getPlace(), "")));
        certificates.findByStudentOrderByIssuedAtDesc(student).forEach(certificate -> entries.add(new TimeMachineEntry(
                certificate.getIssuedAt(), "Certificate", certificate.getEvent().getName(),
                certificate.getType(), certificate.getReference())));
        entries.sort(Comparator.comparing(TimeMachineEntry::occurredAt,
                Comparator.nullsLast(Comparator.naturalOrder())));

        response.setContentType("text/csv");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename=\"eventsphere-time-machine.csv\"");
        response.setHeader("Cache-Control", "private, no-store");
        var writer=response.getWriter();
        writer.write("date,type,event,details,reference\r\n");
        for(TimeMachineEntry entry:entries) {
            writer.write(csvCell(entry.occurredAt()==null?"":entry.occurredAt().toString()));
            writer.write(',');
            writer.write(csvCell(entry.type()));
            writer.write(',');
            writer.write(csvCell(entry.event()));
            writer.write(',');
            writer.write(csvCell(entry.details()));
            writer.write(',');
            writer.write(csvCell(entry.reference()));
            writer.write("\r\n");
        }
        writer.flush();
    }

    private String csvCell(String value) {
        String safe=value==null?"":value;
        if(safe.matches("(?s)^[\\s\\u0000-\\u001F]*[=+@\\-].*")) safe="'"+safe;
        return "\""+safe.replace("\"","\"\"")+"\"";
    }

    private record TimeMachineEntry(Instant occurredAt, String type, String event, String details, String reference) {}
    @GetMapping("/certificates")
    public String certificateCentre(@AuthenticationPrincipal UserDetails d,Model m){
        User student=user(d);
        m.addAttribute("student",student);
        m.addAttribute("certificates",certificates.findByStudentOrderByIssuedAtDesc(student));
        return "certificate-centre";
    }
    @GetMapping("/certificates/{reference}/download")
    public String downloadCertificate(@AuthenticationPrincipal UserDetails d,@PathVariable String reference,
                                      Model model,HttpServletResponse response){
        User student=user(d);
        Certificate certificate=certificates.findByReference(reference).orElseThrow();
        if(!certificate.getStudent().getId().equals(student.getId()))
            throw new org.springframework.security.access.AccessDeniedException("Certificate belongs to another student");
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=EventSphere-Certificate-"+certificate.getId()+".html");
        model.addAttribute("certificate",certificate);
        model.addAttribute("qrDataUri",certificateQr.verificationQrDataUri(certificate.getReference()));
        return "certificate-download";
    }
    @GetMapping("/teams") public String teams(@AuthenticationPrincipal UserDetails d,Model m){
        User student=user(d);
        m.addAttribute("teams",teams.findByLeader(student));
        m.addAttribute("joinedTeams",teamMembers.findByUserAndAcceptedTrue(student).stream()
                .map(TeamMember::getTeam)
                .filter(team -> !team.getLeader().getId().equals(student.getId()))
                .toList());
        m.addAttribute("receivedInvitations",teamInvitations.findByInviteeAndStatusOrderByCreatedAtDesc(
                student,TeamInvitationStatus.PENDING));
        m.addAttribute("teamEvents",events.findByStatusIn(publicEventStatuses()).stream()
                .filter(event -> event.getParticipationType()==ParticipationType.TEAM)
                .toList());
        return "teams";
    }
    @Transactional
    @PostMapping("/teams")
    public String createTeam(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam String name){
        User student=user(d);
        StudentProfile profile=profiles.findByUser(student)
                .orElseThrow(() -> new IllegalArgumentException("Student profile is required"));
        Event event=events.findById(eventId).orElseThrow();
        if(!event.getStatus().isPublic() || event.getParticipationType()!=ParticipationType.TEAM)
            throw new IllegalArgumentException("Teams can only be created for approved team events");
        if(event.getMinTeamSize()<2 || event.getMaxTeamSize()<event.getMinTeamSize())
            throw new IllegalArgumentException("Event team size rules are invalid");
        eligibility.requireEligible(event,profile);
        if(name==null || name.isBlank() || name.length()>120)
            throw new IllegalArgumentException("Team name must contain 1 to 120 characters");
        if(teams.existsByEventAndLeader(event,student))
            throw new IllegalArgumentException("You already lead a team for this event");
        Team team=new Team();
        team.setEvent(event);
        team.setName(name.trim());
        team.setLeader(student);
        teams.save(team);
        TeamMember leader=new TeamMember();
        leader.setTeam(team);
        leader.setUser(student);
        leader.setAccepted(true);
        teamMembers.save(leader);
        return "redirect:/student/teams";
    }
    @Transactional
    @PostMapping("/teams/{id}/invitations")
    public String inviteToTeam(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,
                               @RequestParam String inviteeEmail) {
        User inviter=user(d);
        Team team=teams.findByIdForUpdate(id).orElseThrow();
        requireTeamLeader(inviter,team);
        requireInvitableTeam(team.getEvent());
        StudentProfile inviterProfile=profiles.findByUser(inviter)
                .orElseThrow(() -> new IllegalArgumentException("Student profile is required"));
        eligibility.requireEligible(team.getEvent(),inviterProfile);

        if(inviteeEmail==null || inviteeEmail.isBlank() || inviteeEmail.length()>254)
            throw new IllegalArgumentException("Enter a valid student email address");
        User invitee=users.findByEmailIgnoreCase(inviteeEmail.trim())
                .orElseThrow(() -> new IllegalArgumentException("No eligible student was found for that email"));
        requireEligibleStudent(team.getEvent(),invitee);
        if(teamMembers.existsByTeamAndUser(team,invitee))
            throw new IllegalArgumentException("This student is already a team member");
        long memberCount=teamMembers.countByTeam(team);
        long pendingCount=teamInvitations.countByTeamAndStatus(team,TeamInvitationStatus.PENDING);
        if(memberCount+pendingCount>=team.getEvent().getMaxTeamSize())
            throw new IllegalArgumentException("The team has reached its maximum size");

        Optional<TeamInvitation> existingInvitation=teamInvitations.findByTeamAndInvitee(team,invitee);
        if(existingInvitation.isPresent()
                && (existingInvitation.get().getStatus()==TeamInvitationStatus.PENDING
                    || existingInvitation.get().getStatus()==TeamInvitationStatus.ACCEPTED))
            throw new IllegalArgumentException("An active invitation already exists for this student");
        TeamInvitation invitation=existingInvitation.orElseGet(TeamInvitation::new);
        invitation.setTeam(team);
        invitation.setInviter(inviter);
        invitation.setInvitee(invitee);
        invitation.setStatus(TeamInvitationStatus.PENDING);
        invitation.setCreatedAt(Instant.now());
        invitation.setRespondedAt(null);
        teamInvitations.save(invitation);
        return "redirect:/student/teams";
    }

    @Transactional
    @PostMapping("/team-invitations/{id}/accept")
    public String acceptTeamInvitation(@AuthenticationPrincipal UserDetails d,@PathVariable Long id) {
        User invitee=user(d);
        TeamInvitation invitation=teamInvitations.findById(id).orElseThrow();
        requireInvitationRecipient(invitee,invitation);
        Team team=teams.findByIdForUpdate(invitation.getTeam().getId()).orElseThrow();
        invitation=teamInvitations.findById(id).orElseThrow();
        if(invitation.getStatus()!=TeamInvitationStatus.PENDING)
            throw new IllegalArgumentException("Only pending team invitations can be accepted");
        requireInvitableTeam(team.getEvent());
        requireEligibleStudent(team.getEvent(),invitee);
        if(teamMembers.existsByTeamAndUser(team,invitee))
            throw new IllegalArgumentException("You are already a member of this team");
        if(teamMembers.countByTeam(team)>=team.getEvent().getMaxTeamSize())
            throw new IllegalArgumentException("The team has reached its maximum size");

        TeamMember member=new TeamMember();
        member.setTeam(team);
        member.setUser(invitee);
        member.setAccepted(true);
        teamMembers.save(member);
        invitation.setStatus(TeamInvitationStatus.ACCEPTED);
        invitation.setRespondedAt(Instant.now());
        teamInvitations.save(invitation);
        return "redirect:/student/teams";
    }

    @Transactional
    @PostMapping("/team-invitations/{id}/reject")
    public String rejectTeamInvitation(@AuthenticationPrincipal UserDetails d,@PathVariable Long id) {
        User invitee=user(d);
        TeamInvitation invitation=teamInvitations.findById(id).orElseThrow();
        requireInvitationRecipient(invitee,invitation);
        if(invitation.getStatus()!=TeamInvitationStatus.PENDING)
            throw new IllegalArgumentException("Only pending team invitations can be rejected");
        invitation.setStatus(TeamInvitationStatus.REJECTED);
        invitation.setRespondedAt(Instant.now());
        teamInvitations.save(invitation);
        return "redirect:/student/teams";
    }

    private void requireTeamLeader(User student,Team team) {
        if(!team.getLeader().getId().equals(student.getId()))
            throw new org.springframework.security.access.AccessDeniedException("Only the team leader can invite members");
    }

    private void requireInvitationRecipient(User student,TeamInvitation invitation) {
        if(!invitation.getInvitee().getId().equals(student.getId()))
            throw new org.springframework.security.access.AccessDeniedException("This invitation belongs to another student");
    }

    private void requireInvitableTeam(Event event) {
        if(!event.getStatus().isPublic() || event.getParticipationType()!=ParticipationType.TEAM)
            throw new IllegalArgumentException("Invitations are only available for approved team events");
        if(event.getMinTeamSize()<2 || event.getMaxTeamSize()<event.getMinTeamSize())
            throw new IllegalArgumentException("Event team size rules are invalid");
    }

    private void requireEligibleStudent(Event event,User student) {
        boolean isStudent=student.getRoles().stream().anyMatch(role -> "STUDENT".equals(role.getName()));
        if(!student.isActive() || !isStudent)
            throw new IllegalArgumentException("Invitations can only be sent to active student accounts");
        StudentProfile profile=profiles.findByUser(student)
                .orElseThrow(() -> new IllegalArgumentException("The invited student must have a profile"));
        eligibility.requireEligible(event,profile);
    }
    @GetMapping("/notifications") public String notifications(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);m.addAttribute("notifications",notifications.findByRecipientOrderByCreatedAtDesc(u));return "notifications";
    }
    @PostMapping("/notifications/{id}/read")
    public String read(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Notification n=notifications.findById(id).orElseThrow();
        ownership.requireNotificationOwner(user(d),n);
        n.setReadFlag(true);notifications.save(n);return "redirect:/student/notifications";
    }

    @PostMapping("/registrations/{id}/cancel")
    public String cancelRegistration(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Registration registration=registrations.findById(id).orElseThrow();
        ownership.requireRegistrationOwner(user(d),registration);
        if(registration.getStatus()==RegistrationStatus.CANCELLED)
            throw new IllegalArgumentException("Registration is already cancelled");
        registrationService.cancel(registration);
        return "redirect:/student/registrations";
    }
}
