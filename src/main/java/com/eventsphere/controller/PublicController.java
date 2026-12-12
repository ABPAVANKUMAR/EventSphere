
package com.eventsphere.controller;

import com.eventsphere.entity.*;
import com.eventsphere.dto.OrganizerRegistrationForm;
import com.eventsphere.dto.StudentRegistrationForm;
import com.eventsphere.repository.*;
import com.eventsphere.service.RegistrationService;
import com.eventsphere.service.StudentRegistrationService;
import com.eventsphere.service.OrganizerRegistrationService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BindingResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.*;

@Controller
public class PublicController {

    private final EventRepository events;
    private final InstitutionRepository institutions;
    private final UniversityRepository universities;
    private final DepartmentRepository departments;
    private final RoleRepository roles;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final StudentProfileRepository profiles;
    private final OrganizerProfileRepository organizers;
    private final RegistrationRepository registrations;
    private final RegistrationService registrationService;
    private final MissionRepository missions;
    private final NotificationRepository notifications;
    private final CertificateRepository certificateRepository;
    private final StudentRegistrationService studentRegistrationService;
    private final OrganizerRegistrationService organizerRegistrationService;

    public PublicController(
            EventRepository events,
            InstitutionRepository institutions,
            UniversityRepository universities,
            DepartmentRepository departments,
            RoleRepository roles,
            UserRepository users,
            PasswordEncoder encoder,
            StudentProfileRepository profiles,
            OrganizerProfileRepository organizers,
            RegistrationRepository registrations,
            RegistrationService registrationService,
            MissionRepository missions,
            NotificationRepository notifications,
            CertificateRepository certificateRepository,
            StudentRegistrationService studentRegistrationService,
            OrganizerRegistrationService organizerRegistrationService) {

        this.events = events;
        this.institutions = institutions;
        this.universities = universities;
        this.departments = departments;
        this.roles = roles;
        this.users = users;
        this.encoder = encoder;
        this.profiles = profiles;
        this.organizers = organizers;
        this.registrations = registrations;
        this.registrationService = registrationService;
        this.missions = missions;
        this.notifications = notifications;
        this.certificateRepository = certificateRepository;
        this.studentRegistrationService = studentRegistrationService;
        this.organizerRegistrationService = organizerRegistrationService;
    }

    static java.util.List<EventStatus> publicEventStatuses() {
        return java.util.List.of(EventStatus.APPROVED, EventStatus.PUBLISHED,
                EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED);
    }

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        model.addAttribute("events", events.findByStatusIn(publicEventStatuses()));

        if (auth != null) {
            if (auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")))
                return "redirect:/admin";

            if (auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_INSTITUTION_ADMIN")))
                return "redirect:/institution";

            if (auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ORGANIZER")))
                return "redirect:/organizer";

            if (auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT")))
                return "redirect:/student";
        }

        return "landing";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/institutions")
    public String institutions(Model model) {
        model.addAttribute("institutions", institutions.findAll());
        return "institutions";
    }

    @GetMapping("/universities")
    public String universities(Model model) {
        model.addAttribute("universities", universities.findAll());
        return "universities";
    }

    // STUDENT REGISTRATION

    @GetMapping("/register/student")
    public String studentReg(Model model) {
        prepareStudentRegistration(model);
        model.addAttribute("registrationForm", new StudentRegistrationForm());
        return "register-student";
    }

    @PostMapping("/register/student")
    public String registerStudent(
            @Valid @ModelAttribute("registrationForm") StudentRegistrationForm form,
            BindingResult bindingResult,
            Model model) {
        if(bindingResult.hasErrors()) {
            form.setPassword("");
            prepareStudentRegistration(model);
            return "register-student";
        }
        try {
            studentRegistrationService.register(form);
            return "redirect:/login?registered";
        } catch(IllegalArgumentException ex) {
            bindingResult.reject("registration.invalid", ex.getMessage());
        } catch(DataIntegrityViolationException ex) {
            bindingResult.reject("registration.duplicate", "An account with this email already exists.");
        }
        form.setPassword("");
        prepareStudentRegistration(model);
        return "register-student";
    }

    private void prepareStudentRegistration(Model model) {
        model.addAttribute("institutions", institutions.findAll());
        model.addAttribute("departments", departments.findAll());
    }

    // ORGANIZER REGISTRATION

    @GetMapping("/register/organizer")
    public String organizerReg(Model model) {
        prepareOrganizerRegistration(model);
        model.addAttribute("registrationForm", new OrganizerRegistrationForm());
        return "register-organizer";
    }

    @PostMapping("/register/organizer")
    public String registerOrganizer(
            @Valid @ModelAttribute("registrationForm") OrganizerRegistrationForm form,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            form.setPassword("");
            prepareOrganizerRegistration(model);
            model.addAttribute("registrationErrors", bindingResult.getGlobalErrors().stream()
                    .map(org.springframework.validation.ObjectError::getDefaultMessage).toList());
            return "register-organizer";
        }
        try {
            organizerRegistrationService.register(form);
            return "redirect:/login?registered";
        } catch (IllegalArgumentException ex) {
            bindingResult.reject("registration.invalid", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            bindingResult.reject("registration.conflict",
                    "The account could not be created. Check whether this email is already registered and try again.");
        }
        form.setPassword("");
        prepareOrganizerRegistration(model);
        model.addAttribute("registrationErrors", bindingResult.getGlobalErrors().stream()
                .map(org.springframework.validation.ObjectError::getDefaultMessage).toList());
        return "register-organizer";
    }

    private void prepareOrganizerRegistration(Model model) {
        model.addAttribute("institutions", institutions.findAll());
        model.addAttribute("departments", departments.findAll());
    }

    // EVENT DISCOVERY

    @GetMapping("/events")
    public String discovery(
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String institution,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String mode,
            @RequestParam(required = false) String search,
            Model model) {

        List<Event> result = events.findByStatusIn(publicEventStatuses())
                .stream()
                .filter(e ->
                        (level == null || level.isBlank()
                                || e.getLevel().name().equalsIgnoreCase(level))
                        &&
                        (category == null || category.isBlank()
                                || e.getCategory().getName().equalsIgnoreCase(category))
                        &&
                        (institution == null || institution.isBlank()
                                || e.getOrganizingInstitution().getName()
                                .toLowerCase().contains(institution.toLowerCase()))
                        &&
                        (city == null || city.isBlank()
                                || Objects.toString(e.getCity(), "")
                                .equalsIgnoreCase(city))
                        &&
                        (mode == null || mode.isBlank()
                                || ("online".equalsIgnoreCase(mode) == e.isOnline()))
                        &&
                        (search == null || search.isBlank()
                                || e.getName().toLowerCase().contains(search.toLowerCase()))
                )
                .toList();

        model.addAttribute("events", result);
        model.addAttribute("levels", EventLevel.values());
        model.addAttribute("institutions", institutions.findAll());

        return "events";
    }

    @GetMapping("/events/{id}")
    public String eventDetail(
            @PathVariable Long id,
            Model model,
            Principal principal) {

        Event event = events.findById(id).orElseThrow();
        if (!event.getStatus().isPublic()) {
            throw new NoSuchElementException("Event not found");
        }
        model.addAttribute("event", event);

        if (principal != null) {
            User user = users.findByEmail(principal.getName()).orElseThrow();
            model.addAttribute(
                    "registered",
                    registrations.findByEventAndStudent(event, user).isPresent()
            );
        }

        return "event-detail";
    }

    @PostMapping("/events/{id}/register")
    public String register(
            @PathVariable Long id,
            Principal principal,
            Model model) {

        User user = users.findByEmail(principal.getName()).orElseThrow();
        Event event = events.findById(id).orElseThrow();

        try {
            registrationService.register(event, user);
            return "redirect:/student/registrations?success";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("event", event);
            return "event-detail";
        }
    }

    @GetMapping("/certificates/verify/{reference}")
    public String verifyCertificate(
            @PathVariable String reference,
            Model model) {

        var certificate = certificateRepository.findByReference(reference);

        model.addAttribute("reference", reference);
        model.addAttribute("certificate", certificate.orElse(null));

        return "certificate-verification";
    }
}
