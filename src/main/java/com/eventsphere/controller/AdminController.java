package com.eventsphere.controller;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.AuditLogService;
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
    public AdminController(UserRepository users,InstitutionRepository institutions,UniversityRepository universities,DepartmentRepository departments,
            EventRepository events,OrganizerProfileRepository organizers,RegistrationRepository registrations,EventCategoryRepository categories,
            AuditLogService auditLogs){
        this.users=users;this.institutions=institutions;this.universities=universities;this.departments=departments;this.events=events;
        this.organizers=organizers;this.registrations=registrations;this.categories=categories;
        this.auditLogs=auditLogs;
    }
    private User user(UserDetails details){return users.findByEmail(details.getUsername()).orElseThrow();}
    @GetMapping public String dashboard(Model m){
        m.addAttribute("users",users.findAll());m.addAttribute("institutions",institutions.findAll());m.addAttribute("universities",universities.findAll());
        m.addAttribute("departments",departments.findAll());m.addAttribute("events",events.findAll());m.addAttribute("registrations",registrations.findAll());
        m.addAttribute("pendingEvents",events.findByStatus(EventStatus.PENDING_APPROVAL));m.addAttribute("organizers",organizers.findAll());m.addAttribute("categories",categories.findAll());
        return "admin-dashboard";
    }
    @PostMapping("/events/{id}/approve") @Transactional
    public String approve(@AuthenticationPrincipal UserDetails details,@PathVariable Long id){
        Event e=events.findById(id).orElseThrow();e.setStatus(EventStatus.APPROVED);e.setRejectionReason(null);events.save(e);
        auditLogs.record(user(details),"ADMIN_EVENT_APPROVED","EVENT",e.getId(),e.getName());
        return "redirect:/admin";
    }
    @PostMapping("/events/{id}/reject") @Transactional
    public String reject(@AuthenticationPrincipal UserDetails details,@PathVariable Long id,@RequestParam String reason){
        Event e=events.findById(id).orElseThrow();e.setStatus(EventStatus.REJECTED);e.setRejectionReason(reason);events.save(e);
        auditLogs.record(user(details),"ADMIN_EVENT_REJECTED","EVENT",e.getId(),e.getName());
        return "redirect:/admin";
    }
    @PostMapping("/users/{id}/toggle") public String toggleUser(@PathVariable Long id){User u=users.findById(id).orElseThrow();u.setActive(!u.isActive());users.save(u);return "redirect:/admin";}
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
        OrganizerProfile p=organizers.findById(id).orElseThrow();p.setApproved(true);organizers.save(p);
        auditLogs.record(user(details),"ADMIN_ORGANIZER_APPROVED","ORGANIZER_PROFILE",p.getId(),p.getUser().getEmail());
        return "redirect:/admin";
    }
}
