package com.eventsphere.controller;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.InstitutionScopeService;
import com.eventsphere.service.OrganizerApprovalService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/institution")
public class InstitutionController {
    private final UserRepository users;
    private final InstitutionScopeService scope;
    private final StudentProfileRepository students;
    private final OrganizerProfileRepository organizers;
    private final DepartmentRepository departments;
    private final EventRepository events;
    private final OrganizerApprovalService organizerApproval;

    public InstitutionController(UserRepository users, InstitutionScopeService scope,
                                 StudentProfileRepository students, OrganizerProfileRepository organizers,
                                 DepartmentRepository departments, EventRepository events,
                                 OrganizerApprovalService organizerApproval) {
        this.users = users;
        this.scope = scope;
        this.students = students;
        this.organizers = organizers;
        this.departments = departments;
        this.events = events;
        this.organizerApproval = organizerApproval;
    }

    private User authenticatedUser(UserDetails details) {
        return users.findByEmail(details.getUsername()).orElseThrow();
    }

    @GetMapping
    public String dashboard(@AuthenticationPrincipal UserDetails details, Model model) {
        Institution institution = scope.requireInstitution(authenticatedUser(details));
        model.addAttribute("institution", institution);
        model.addAttribute("students", students.findByInstitution(institution));
        model.addAttribute("organizers", organizers.findByInstitution(institution));
        model.addAttribute("departments", departments.findAll().stream()
                .filter(department -> institution.getId().equals(department.getInstitution().getId()))
                .toList());
        model.addAttribute("events", events.findByOrganizingInstitution(institution));
        return "institution-dashboard";
    }

    @PostMapping("/departments")
    public String addDepartment(@AuthenticationPrincipal UserDetails details,
                                @RequestParam String name, @RequestParam String code) {
        Institution institution = scope.requireInstitution(authenticatedUser(details));
        Department department = new Department();
        department.setName(name.trim());
        department.setCode(code.trim().toUpperCase());
        department.setInstitution(institution);
        departments.save(department);
        return "redirect:/institution";
    }

    @PostMapping("/organizers/{id}/approve")
    public String approveOrganizer(@AuthenticationPrincipal UserDetails details, @PathVariable Long id) {
        Institution institution = scope.requireInstitution(authenticatedUser(details));
        OrganizerProfile organizer = organizers.findById(id).orElseThrow();
        scope.requireInstitutionMatch(authenticatedUser(details), organizer.getInstitution());
        organizerApproval.approve(id);
        return "redirect:/institution";
    }
}
