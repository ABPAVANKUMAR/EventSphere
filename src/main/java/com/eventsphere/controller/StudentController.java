package com.eventsphere.controller;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.XPService;
import com.eventsphere.service.OwnershipService;
import com.eventsphere.service.RegistrationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@Controller @RequestMapping("/student")
public class StudentController {
    private final UserRepository users; private final StudentProfileRepository profiles; private final EventRepository events;
    private final RegistrationRepository registrations; private final NotificationRepository notifications;
    private final XPTransactionRepository xp; private final MissionRepository missions;
    private final MissionCompletionRepository completions; private final HeroNominationRepository heroes;
    private final CertificateRepository certificates; private final TeamRepository teams; private final TeamMemberRepository teamMembers;
    private final InstitutionRepository institutions; private final DepartmentRepository departments;
    private final XPService xpService;
    private final OwnershipService ownership;
    private final RegistrationService registrationService;
    public StudentController(UserRepository users, StudentProfileRepository profiles, EventRepository events,
            RegistrationRepository registrations, NotificationRepository notifications, XPTransactionRepository xp,
            MissionRepository missions, MissionCompletionRepository completions, HeroNominationRepository heroes,
            CertificateRepository certificates, TeamRepository teams, TeamMemberRepository teamMembers,
            InstitutionRepository institutions, DepartmentRepository departments,             XPService xpService,
            OwnershipService ownership,
            RegistrationService registrationService) {
        this.users=users; this.profiles=profiles; this.events=events; this.registrations=registrations;
        this.notifications=notifications; this.xp=xp; this.missions=missions; this.completions=completions;
        this.heroes=heroes; this.certificates=certificates; this.teams=teams; this.teamMembers=teamMembers;
        this.institutions=institutions; this.departments=departments; this.xpService=xpService;
        this.ownership=ownership; this.registrationService=registrationService;
    }
    private User user(UserDetails d){return users.findByEmail(d.getUsername()).orElseThrow();}
    @GetMapping public String dashboard(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d); StudentProfile p=profiles.findByUser(u).orElse(null);
        m.addAttribute("profile",p);m.addAttribute("registrations",registrations.findByStudent(u));
        m.addAttribute("notifications",notifications.findByRecipientOrderByCreatedAtDesc(u));
        m.addAttribute("recommended",events.findByStatus(EventStatus.APPROVED).stream().limit(4).toList());
        return "student-dashboard";
    }
    @GetMapping("/registrations") public String registrations(@AuthenticationPrincipal UserDetails d,Model m){
        m.addAttribute("registrations",registrations.findByStudent(user(d)));return "registrations";
    }
    @GetMapping("/profile") public String profile(@AuthenticationPrincipal UserDetails d,Model m){
        m.addAttribute("profile",profiles.findByUser(user(d)).orElse(null));m.addAttribute("institutions",institutions.findAll());m.addAttribute("departments",departments.findAll());return "student-profile";
    }
    @PostMapping("/profile")
    public String saveProfile(@AuthenticationPrincipal UserDetails d,@RequestParam Long institutionId,@RequestParam Long departmentId,
            @RequestParam Integer academicYear,@RequestParam String interests,@RequestParam String technicalSkills,
            @RequestParam String nonTechnicalSkills,@RequestParam String preferredCategories,@RequestParam String preferredParticipationType){
        StudentProfile p=profiles.findByUser(user(d)).orElseThrow();
        ownership.requireStudentProfileOwner(user(d),p);
        Institution institution=institutions.findById(institutionId).orElseThrow();
        Department department=departments.findById(departmentId).orElseThrow();
        if(department.getInstitution()==null || !institution.getId().equals(department.getInstitution().getId()))
            throw new IllegalArgumentException("Department does not belong to the selected institution");
        p.setInstitution(institution);p.setDepartment(department);
        p.setAcademicYear(academicYear);p.setInterests(interests);p.setTechnicalSkills(technicalSkills);p.setNonTechnicalSkills(nonTechnicalSkills);
        p.setPreferredCategories(preferredCategories);p.setPreferredParticipationType(preferredParticipationType);profiles.save(p);return "redirect:/student/profile";
    }
    @GetMapping("/xp") public String xp(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);m.addAttribute("xp",xp.findByStudent(u));m.addAttribute("profile",profiles.findByUser(u).orElse(null));return "campus-xp";
    }
    @GetMapping("/missions") public String missions(@AuthenticationPrincipal UserDetails d,Model m){
        m.addAttribute("missions",missions.findAll());m.addAttribute("completions",completions.findAll());return "missions";
    }
    @PostMapping("/missions/{id}/submit")
    public String submitMission(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,@RequestParam String evidence){
        MissionCompletion c=new MissionCompletion();c.setMission(missions.findById(id).orElseThrow());c.setStudent(user(d));c.setEvidence(evidence);completions.save(c);return "redirect:/student/missions";
    }
    @GetMapping("/heroes") public String heroes(Model m){m.addAttribute("nominations",heroes.findAll());m.addAttribute("students",users.findAll());return "heroes";}
    @PostMapping("/heroes")
    public String nominate(@AuthenticationPrincipal UserDetails d,@RequestParam Long nomineeId,@RequestParam String reason){
        User n=user(d);User nominee=users.findById(nomineeId).orElseThrow();
        if(n.getId().equals(nominee.getId()))throw new IllegalArgumentException("Self-nomination is not allowed");
        HeroNomination h=new HeroNomination();h.setNominator(n);h.setNominee(nominee);h.setReason(reason);heroes.save(h);return "redirect:/student/heroes";
    }
    @GetMapping("/timeline") public String timeline(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);m.addAttribute("registrations",registrations.findByStudent(u));m.addAttribute("xp",xp.findByStudent(u));m.addAttribute("certificates",certificates.findAll());return "timeline";
    }
    @GetMapping("/teams") public String teams(Model m){m.addAttribute("teams",teams.findAll());return "teams";}
    @PostMapping("/teams")
    public String createTeam(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam String name){
        Team t=new Team();t.setEvent(events.findById(eventId).orElseThrow());t.setName(name);t.setLeader(user(d));teams.save(t);
        TeamMember member=new TeamMember();member.setTeam(t);member.setUser(user(d));member.setAccepted(true);teamMembers.save(member);return "redirect:/student/teams";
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
