package com.eventsphere.controller;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.AuditLogService;
import com.eventsphere.service.EventPublicationNotificationService;
import com.eventsphere.service.OrganizerApprovalService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

@Controller @RequestMapping("/admin")
public class AdminController {
    private final UserRepository users; private final InstitutionRepository institutions; private final UniversityRepository universities;
    private final DepartmentRepository departments; private final EventRepository events; private final OrganizerProfileRepository organizers;
    private final RegistrationRepository registrations; private final EventCategoryRepository categories;
    private final AuditLogService auditLogs;
    private final EventPublicationNotificationService publicationNotifications;
    private final OrganizerApprovalService organizerApproval;
    private final com.eventsphere.repository.AuditLogRepository auditLogRepository;
    private final com.eventsphere.service.BrochureService brochureService;
    private final NotificationRepository notifications;
    public AdminController(UserRepository users,InstitutionRepository institutions,UniversityRepository universities,DepartmentRepository departments,
            EventRepository events,OrganizerProfileRepository organizers,RegistrationRepository registrations,EventCategoryRepository categories,
            AuditLogService auditLogs, EventPublicationNotificationService publicationNotifications,
            OrganizerApprovalService organizerApproval, com.eventsphere.repository.AuditLogRepository auditLogRepository,
            com.eventsphere.service.BrochureService brochureService, NotificationRepository notifications){
        this.users=users;this.institutions=institutions;this.universities=universities;this.departments=departments;this.events=events;
        this.organizers=organizers;this.registrations=registrations;this.categories=categories;
        this.auditLogs=auditLogs;
        this.publicationNotifications=publicationNotifications;
        this.organizerApproval=organizerApproval; this.auditLogRepository=auditLogRepository;
        this.brochureService=brochureService; this.notifications=notifications;
    }
    private User user(UserDetails details){return users.findByEmail(details.getUsername()).orElseThrow();}
    private void requireNotOwnEvent(User actor, Event e){
        if (e.getOrganizer() != null && e.getOrganizer().getId().equals(actor.getId()))
            throw new org.springframework.security.access.AccessDeniedException("Organizers cannot review or approve their own events");
    }
    @GetMapping public String dashboard(Model m){
        m.addAttribute("users",users.findAll());m.addAttribute("institutions",institutions.findAll());m.addAttribute("universities",universities.findAll());
        m.addAttribute("departments",departments.findAll());m.addAttribute("events",events.findAll());m.addAttribute("registrations",registrations.findAll());
        m.addAttribute("pendingEvents",events.findByStatus(EventStatus.PENDING_APPROVAL));m.addAttribute("organizers",organizers.findAll());
        m.addAttribute("pendingOrganizerApplications",organizers.findAll().stream()
                .filter(profile -> !profile.isEffectivelyApproved()).toList());
        m.addAttribute("categories",categories.findAll());
        m.addAttribute("allInstitutions",institutions.findAll());
        m.addAttribute("allUniversities",universities.findAll());
        return "admin-dashboard";
    }
    @GetMapping("/events/approvals") public String eventApprovals(Model m){
        var pending=events.findByStatus(EventStatus.PENDING_APPROVAL);
        var approved=events.findByStatus(EventStatus.APPROVED);
        var rejected=events.findByStatus(EventStatus.REJECTED);
        m.addAttribute("pendingEvents",pending);
        m.addAttribute("pendingCount",pending.size());
        m.addAttribute("approvedCount",approved.size());
        m.addAttribute("rejectedCount",rejected.size());
        m.addAttribute("recentApproved",approved.stream().limit(10).toList());
        m.addAttribute("recentRejected",rejected.stream().limit(10).toList());
        java.util.Map<Long,EventBrochure> brochureByEvent=new java.util.HashMap<>();
        pending.forEach(e -> brochureService.latestBrochure(e).ifPresent(b -> brochureByEvent.put(e.getId(), b)));
        m.addAttribute("brochureByEvent",brochureByEvent);
        var modifications=events.findByStatus(EventStatus.REQUIRES_MODIFICATION);
        var postponed=events.findByStatus(EventStatus.POSTPONED);
        m.addAttribute("modificationEvents",modifications);
        m.addAttribute("modificationCount",modifications.size());
        m.addAttribute("postponedEvents",postponed);
        m.addAttribute("postponedCount",postponed.size());
        return "admin-event-approvals";
    }
    @PostMapping("/events/{id}/approve") @Transactional
    public String approve(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,
            org.springframework.web.servlet.mvc.support.RedirectAttributes flash){
        Event e=events.findByIdForUpdate(id).orElseThrow();
        if(e.getStatus()!=EventStatus.PENDING_APPROVAL)
            throw new IllegalArgumentException("Only pending events can be approved.");
        requireNotOwnEvent(user(details), e);
        var latestBrochure = brochureService.latestBrochure(e);
        if (latestBrochure.isPresent() && latestBrochure.get().getStatus()==BrochureStatus.CORRECTION_REQUESTED)
            throw new IllegalArgumentException("A corrected brochure is still awaited from the organizer. Approve only after the organizer uploads a new version.");
        e.setStatus(EventStatus.APPROVED);e.setRejectionReason(null);events.save(e);
        if (latestBrochure.isPresent() && latestBrochure.get().getStatus()==BrochureStatus.PENDING) {
            brochureService.approveLatest(e, user(details).getEmail());
            auditLogs.record(user(details),"ADMIN_BROCHURE_APPROVED","EVENT_BROCHURE",latestBrochure.get().getId(),
                    "eventId="+e.getId()+";version="+latestBrochure.get().getVersionNumber());
        }
        publicationNotifications.notifyEligibleStudents(e);
        auditLogs.record(user(details),"ADMIN_EVENT_APPROVED","EVENT",e.getId(),e.getName());
        flash.addFlashAttribute("success","Event approved and published to eligible students: "+e.getName());
        return "redirect:/admin/events/approvals";
    }
    @PostMapping("/events/{id}/reject") @Transactional
    public String reject(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,@RequestParam String reason,
            org.springframework.web.servlet.mvc.support.RedirectAttributes flash){
        if(reason==null || reason.isBlank()) throw new IllegalArgumentException("A rejection reason is required.");
        Event e=events.findByIdForUpdate(id).orElseThrow();
        if(e.getStatus()!=EventStatus.PENDING_APPROVAL)
            throw new IllegalArgumentException("Only pending events can be rejected.");
        requireNotOwnEvent(user(details), e);
        e.setStatus(EventStatus.REJECTED);e.setRejectionReason(reason.trim());events.save(e);
        auditLogs.record(user(details),"ADMIN_EVENT_REJECTED","EVENT",e.getId(),e.getName());
        flash.addFlashAttribute("success","Event rejected: "+e.getName());
        return "redirect:/admin/events/approvals";
    }
    @PostMapping("/events/{id}/brochure/correction") @Transactional
    public String requestBrochureCorrection(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,
            @RequestParam String reason, org.springframework.web.servlet.mvc.support.RedirectAttributes flash){
        if(reason==null || reason.isBlank()) throw new IllegalArgumentException("A correction reason is required.");
        Event e=events.findByIdForUpdate(id).orElseThrow();
        if(e.getStatus()!=EventStatus.PENDING_APPROVAL)
            throw new IllegalArgumentException("Brochure corrections can only be requested for events awaiting approval.");
        requireNotOwnEvent(user(details), e);
        User actor=user(details);
        EventBrochure brochure=brochureService.requestCorrection(e, actor.getEmail(), reason);
        auditLogs.record(actor,"ADMIN_BROCHURE_CORRECTION_REQUESTED","EVENT_BROCHURE",brochure.getId(),
                "eventId="+e.getId()+";version="+brochure.getVersionNumber()+";reason="+reason.trim());
        Notification n=new Notification();
        n.setRecipient(e.getOrganizer()); n.setEvent(e);
        n.setMessage("Admin requested a corrected brochure for \""+e.getName()+"\": "+reason.trim()
                +" Open Organizer → Brochure for this event to upload a corrected version.");
        notifications.save(n);
        flash.addFlashAttribute("success","Corrected brochure requested from the organizer for: "+e.getName());
        return "redirect:/admin/events/approvals";
    }
    @PostMapping("/events/{id}/request-modifications") @Transactional
    public String requestModifications(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,
            @RequestParam String reason, org.springframework.web.servlet.mvc.support.RedirectAttributes flash){
        if(reason==null || reason.isBlank()) throw new IllegalArgumentException("Modification instructions are required.");
        Event e=events.findByIdForUpdate(id).orElseThrow();
        if(e.getStatus()!=EventStatus.PENDING_APPROVAL)
            throw new IllegalArgumentException("Modifications can only be requested for events awaiting approval.");
        requireNotOwnEvent(user(details), e);
        User actor=user(details);
        e.setStatus(EventStatus.REQUIRES_MODIFICATION);
        e.setReviewNote(reason.trim());
        events.save(e);
        auditLogs.record(actor,"ADMIN_EVENT_MODIFICATION_REQUESTED","EVENT",e.getId(),e.getName()+"; note="+reason.trim());
        Notification n=new Notification();
        n.setRecipient(e.getOrganizer()); n.setEvent(e);
        n.setMessage("Admin requested modifications to \""+e.getName()+"\": "+reason.trim()
                +" Please edit the event (My Events → Edit) and resubmit for approval.");
        notifications.save(n);
        flash.addFlashAttribute("success","Modifications requested from the organizer for: "+e.getName());
        return "redirect:/admin/events/approvals";
    }
    @PostMapping("/events/{id}/postpone") @Transactional
    public String postponeEvent(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,
            @RequestParam String reason, org.springframework.web.servlet.mvc.support.RedirectAttributes flash){
        if(reason==null || reason.isBlank()) throw new IllegalArgumentException("A postponement reason is required.");
        Event e=events.findByIdForUpdate(id).orElseThrow();
        if(e.getStatus()!=EventStatus.PENDING_APPROVAL)
            throw new IllegalArgumentException("Postponement can only be recommended for events awaiting approval.");
        requireNotOwnEvent(user(details), e);
        User actor=user(details);
        e.setStatus(EventStatus.POSTPONED);
        e.setReviewNote(reason.trim());
        events.save(e);
        auditLogs.record(actor,"ADMIN_EVENT_POSTPONED_RECOMMENDED","EVENT",e.getId(),e.getName()+"; note="+reason.trim());
        Notification n=new Notification();
        n.setRecipient(e.getOrganizer()); n.setEvent(e);
        n.setMessage("Admin recommended postponing \""+e.getName()+"\": "+reason.trim()
                +" Update the event dates when ready (My Events → Edit) and resubmit for approval.");
        notifications.save(n);
        flash.addFlashAttribute("success","Postponement recommended for: "+e.getName());
        return "redirect:/admin/events/approvals";
    }
    @PostMapping("/users/{id}/toggle") public String toggleUser(@AuthenticationPrincipal UserDetails details,@PathVariable Long id){
        User actor=user(details);
        if(actor.getId().equals(id)) throw new IllegalArgumentException("You cannot deactivate your own admin account.");
        User u=users.findById(id).orElseThrow();u.setActive(!u.isActive());users.save(u);return "redirect:/admin";}
    @PostMapping("/institutions/{id}/verify") @Transactional
    public String verifyInstitution(@AuthenticationPrincipal UserDetails details,@PathVariable Long id){
        User actor=user(details);
        Institution i=institutions.findById(id).orElseThrow();
        if(i.isVerified()) throw new IllegalArgumentException("Institution is already verified.");
        i.setVerified(true); i.setVerifiedBy(actor.getEmail()); i.setVerifiedAt(java.time.Instant.now());
        institutions.save(i);
        auditLogs.record(actor,"ADMIN_INSTITUTION_VERIFIED","INSTITUTION",i.getId(),i.getName()+" ("+i.getCode()+")");
        return "redirect:/admin";
    }
    @PostMapping("/universities/{id}/verify") @Transactional
    public String verifyUniversity(@AuthenticationPrincipal UserDetails details,@PathVariable Long id){
        User actor=user(details);
        University u=universities.findById(id).orElseThrow();
        if(u.isVerified()) throw new IllegalArgumentException("University is already verified.");
        u.setVerified(true); universities.save(u);
        auditLogs.record(actor,"ADMIN_UNIVERSITY_VERIFIED","UNIVERSITY",u.getId(),u.getName()+" ("+u.getCode()+")");
        return "redirect:/admin";
    }
    @GetMapping("/audit-log")
    public String auditLog(Model m){
        m.addAttribute("logs",auditLogRepository.findAllByOrderByCreatedAtDesc(
                org.springframework.data.domain.PageRequest.of(0,100)));
        return "admin-audit";
    }
    @PostMapping("/institutions") public String institution(@RequestParam String name,@RequestParam String code,@RequestParam String institutionType,
            @RequestParam(required=false) Long universityId,@RequestParam String state,@RequestParam String city,@RequestParam String email,@RequestParam(required=false) String website){
        Institution i=new Institution();i.setName(name);i.setCode(code);i.setInstitutionType(institutionType);if(universityId!=null)i.setUniversity(universities.findById(universityId).orElseThrow());
        i.setState(state);i.setCity(city);i.setEmail(email);i.setWebsite(website);i.setVerified(true);institutions.save(i);return "redirect:/admin";
    }
    @PostMapping("/universities") public String university(@RequestParam String name,@RequestParam String code,@RequestParam String location,@RequestParam(required=false) String website){
        University u=new University();u.setName(name);u.setCode(code);u.setLocation(location);u.setWebsite(website);u.setVerified(true);universities.save(u);return "redirect:/admin";
    }
    @PostMapping("/departments") public String department(@RequestParam String name,@RequestParam String code,@RequestParam Long institutionId){
        Department d=new Department();d.setName(name);d.setCode(code);d.setInstitution(institutions.findById(institutionId).orElseThrow());departments.save(d);return "redirect:/admin";
    }
    @PostMapping("/categories") public String category(@RequestParam String name){categories.save(new EventCategory(null,name));return "redirect:/admin";}
    @PostMapping("/organizers/{id}/approve") @Transactional
    public String approveOrganizer(@AuthenticationPrincipal UserDetails details,@PathVariable Long id){
        OrganizerProfile p=organizerApproval.approve(id);
        auditLogs.record(user(details),"ADMIN_ORGANIZER_APPROVED","ORGANIZER_PROFILE",p.getId(),p.getUser().getEmail());
        return "redirect:/admin";
    }
    @PostMapping("/organizers/{id}/reject")
    public String rejectOrganizer(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,@RequestParam String reason){
        OrganizerProfile p=organizerApproval.reject(id,reason);
        auditLogs.record(user(details),"ADMIN_ORGANIZER_REJECTED","ORGANIZER_PROFILE",p.getId(),reason.trim());
        return "redirect:/admin";
    }
}
