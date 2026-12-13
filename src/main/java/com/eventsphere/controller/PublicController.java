
package com.eventsphere.controller;

import com.eventsphere.entity.*;
import com.eventsphere.dto.OrganizerRegistrationForm;
import com.eventsphere.dto.StudentRegistrationForm;
import com.eventsphere.repository.*;
import com.eventsphere.service.CertificateQrService;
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
    private final EventCategoryRepository categories;
    private final StudentRegistrationService studentRegistrationService;
    private final OrganizerRegistrationService organizerRegistrationService;
    private final CertificateQrService certificateQr;
    private final com.eventsphere.service.BrochureService brochureService;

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
            EventCategoryRepository categories,
            StudentRegistrationService studentRegistrationService,
            OrganizerRegistrationService organizerRegistrationService,
            CertificateQrService certificateQr,
            com.eventsphere.service.BrochureService brochureService) {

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
        this.categories = categories;
        this.studentRegistrationService = studentRegistrationService;
        this.organizerRegistrationService = organizerRegistrationService;
        this.certificateQr = certificateQr;
        this.brochureService = brochureService;
    }

    static java.util.List<EventStatus> publicEventStatuses() {
        return java.util.List.of(EventStatus.APPROVED, EventStatus.PUBLISHED,
                EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED);
    }

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        var publicEvents = events.findByStatusIn(publicEventStatuses());
        model.addAttribute("events", publicEvents);
        model.addAttribute("institutionCount", institutions.count());
        model.addAttribute("universityCount", universities.count());
        model.addAttribute("publicEventCount", (long) publicEvents.size());
        model.addAttribute("registrationCount", registrations.count());
        model.addAttribute("categories", categoriesList());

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
    public String login(@RequestParam(required = false) String returnTo,
                        jakarta.servlet.http.HttpSession session) {
        if (returnTo != null && returnTo.startsWith("/") && !returnTo.startsWith("//")
                && !returnTo.contains("://") && returnTo.length() <= 200
                && !returnTo.startsWith("/login")) {
            session.setAttribute("returnTo", returnTo);
        }
        return "login";
    }

    @GetMapping("/institutions")
    public String institutions(Model model,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long universityId,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Boolean verified,
            @RequestParam(defaultValue = "1") int page) {
        List<Institution> result = institutions.findAll().stream()
                .filter(i -> search == null || search.isBlank()
                        || i.getName().toLowerCase().contains(search.toLowerCase())
                        || i.getCode().toLowerCase().contains(search.toLowerCase()))
                .filter(i -> universityId == null
                        || (i.getUniversity() != null && universityId.equals(i.getUniversity().getId())))
                .filter(i -> state == null || state.isBlank()
                        || state.equalsIgnoreCase(Objects.toString(i.getState(), "")))
                .filter(i -> city == null || city.isBlank()
                        || city.equalsIgnoreCase(Objects.toString(i.getCity(), "")))
                .filter(i -> type == null || type.isBlank()
                        || type.equalsIgnoreCase(Objects.toString(i.getInstitutionType(), "")))
                .filter(i -> verified == null || i.isVerified() == verified)
                .sorted(Comparator.comparing(Institution::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        int pageSize = 12;
        int totalPages = Math.max(1, (int) Math.ceil(result.size() / (double) pageSize));
        int safePage = Math.min(Math.max(page, 1), totalPages);
        int from = (safePage - 1) * pageSize;
        model.addAttribute("institutions", result.subList(from, Math.min(from + pageSize, result.size())));
        model.addAttribute("universities", universities.findAll());
        model.addAttribute("page", safePage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalInstitutions", result.size());
        return "institutions";
    }

    @GetMapping("/universities")
    public String universities(Model model,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String state) {
        List<University> result = universities.findAll().stream()
                .filter(u -> search == null || search.isBlank()
                        || u.getName().toLowerCase().contains(search.toLowerCase())
                        || u.getCode().toLowerCase().contains(search.toLowerCase()))
                .filter(u -> state == null || state.isBlank()
                        || state.equalsIgnoreCase(Objects.toString(u.getState(), "")))
                .sorted(Comparator.comparing(University::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        Map<Long, Long> affiliatedCounts = new HashMap<>();
        for (Institution institution : institutions.findAll()) {
            if (institution.getUniversity() != null) {
                affiliatedCounts.merge(institution.getUniversity().getId(), 1L, Long::sum);
            }
        }
        model.addAttribute("universities", result);
        model.addAttribute("affiliatedCounts", affiliatedCounts);
        model.addAttribute("states", universities.findAll().stream()
                .map(University::getState).filter(Objects::nonNull).distinct().sorted().toList());
        return "universities";
    }

    @GetMapping("/universities/{id}")
    public String universityProfile(@PathVariable Long id, Model model) {
        University university = universities.findById(id).orElseThrow();
        List<Institution> affiliated = institutions.findByUniversity(university);
        Set<Long> affiliatedIds = new HashSet<>();
        affiliated.forEach(i -> affiliatedIds.add(i.getId()));
        List<Event> universityEvents = events.findByStatusIn(publicEventStatuses()).stream()
                .filter(e -> e.getOrganizingInstitution() != null
                        && affiliatedIds.contains(e.getOrganizingInstitution().getId()))
                .toList();
        model.addAttribute("university", university);
        model.addAttribute("institutions", affiliated);
        model.addAttribute("events", universityEvents);
        return "university-profile";
    }

    @GetMapping("/leaderboard")
    public String leaderboard(Model model) {
        model.addAttribute("topStudents", profiles.findTopStudentsByXp(
                org.springframework.data.domain.PageRequest.of(0, 20)));
        model.addAttribute("topColleges", profiles.findCollegeXpTotals(
                org.springframework.data.domain.PageRequest.of(0, 10)));
        model.addAttribute("topUniversities", profiles.findUniversityXpTotals(
                org.springframework.data.domain.PageRequest.of(0, 10)));
        return "leaderboard";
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
            @RequestParam(required = false) String university,
            @RequestParam(required = false) String state,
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
                        (university == null || university.isBlank()
                                || (e.getOrganizingInstitution().getUniversity() != null
                                    && e.getOrganizingInstitution().getUniversity().getName()
                                        .toLowerCase().contains(university.toLowerCase())))
                        &&
                        (state == null || state.isBlank()
                                || state.equalsIgnoreCase(Objects.toString(e.getState(), "")))
                        &&
                        (search == null || search.isBlank()
                                || e.getName().toLowerCase().contains(search.toLowerCase()))
                )
                .toList();

        model.addAttribute("events", result);
        model.addAttribute("levels", EventLevel.values());
        model.addAttribute("institutions", institutions.findAll());
        model.addAttribute("universities", universities.findAll());
        model.addAttribute("categories", categoriesList());
        Map<Long, Long> registeredCounts = new HashMap<>();
        if (!result.isEmpty()) {
            registrations.countByEventIdsIn(result, List.of(RegistrationStatus.PENDING,
                            RegistrationStatus.APPROVED, RegistrationStatus.CONFIRMED))
                    .forEach(row -> registeredCounts.put((Long) row[0], (Long) row[1]));
        }
        model.addAttribute("registeredCounts", registeredCounts);

        return "events";
    }

    private List<EventCategory> categoriesList() {
        return categories.findAll().stream()
                .sorted(Comparator.comparing(EventCategory::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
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
        model.addAttribute("registeredCount", registrations.countByEventAndStatusIn(event,
                List.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED, RegistrationStatus.CONFIRMED)));
        var approvedBrochure = brochureService.approvedForPublic(event);
        approvedBrochure.ifPresent(b -> model.addAttribute("brochure", b));
        String legacyBrochureUrl = approvedBrochure.isPresent() ? null : event.getBrochureUrl();
        model.addAttribute("brochureAvailable", approvedBrochure.isPresent() || legacyBrochureUrl != null);
        if (legacyBrochureUrl != null) {
            model.addAttribute("legacyBrochureUrl", legacyBrochureUrl.startsWith("http") ? legacyBrochureUrl : "/files/" + legacyBrochureUrl);
            model.addAttribute("legacyBrochureIsPdf", legacyBrochureUrl.toLowerCase().endsWith(".pdf"));
        }

        if (principal != null) {
            User user = users.findByEmail(principal.getName()).orElseThrow();
            model.addAttribute(
                    "registered",
                    registrations.findByEventAndStudent(event, user).isPresent()
            );
        }

        return "event-detail";
    }

    @GetMapping("/events/{id}/register")
    public String registerViaGet(@PathVariable Long id) {
        // Registration is POST-only (CSRF-protected); send browsers back to the event page.
        return "redirect:/events/" + id;
    }

    @PostMapping("/events/{id}/register")
    public String register(
            @PathVariable Long id,
            Principal principal,
            Model model) {

        if (principal == null) {
            return "redirect:/events/" + id;
        }
        User user = users.findByEmail(principal.getName()).orElseThrow();
        Event event = events.findById(id).orElseThrow();

        try {
            registrationService.register(event, user);
            return "redirect:/student/registrations?success";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("event", event);
            model.addAttribute("registered", registrations.findByEventAndStudent(event, user).isPresent());
            var approvedBrochure = brochureService.approvedForPublic(event);
            approvedBrochure.ifPresent(b -> model.addAttribute("brochure", b));
            String legacyBrochureUrl = approvedBrochure.isPresent() ? null : event.getBrochureUrl();
            model.addAttribute("brochureAvailable", approvedBrochure.isPresent() || legacyBrochureUrl != null);
            if (legacyBrochureUrl != null) {
                model.addAttribute("legacyBrochureUrl", legacyBrochureUrl.startsWith("http") ? legacyBrochureUrl : "/files/" + legacyBrochureUrl);
                model.addAttribute("legacyBrochureIsPdf", legacyBrochureUrl.toLowerCase().endsWith(".pdf"));
            }
        model.addAttribute("registeredCount", registrations.countByEventAndStatusIn(event,
                List.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED, RegistrationStatus.CONFIRMED)));
            return "event-detail";
        }
    }

    @GetMapping("/passport/{userId}")
    public String achievementPassport(@PathVariable Long userId, Model model) {
        User student = users.findById(userId).orElseThrow();
        var profile = profiles.findByUser(student)
                .filter(StudentProfile::isPublicProfile)
                .orElseThrow(() -> new NoSuchElementException("Achievement passport not found"));
        model.addAttribute("student", student);
        model.addAttribute("profile", profile);
        model.addAttribute("certificates", certificateRepository.findByStudentOrderByIssuedAtDesc(student));
        model.addAttribute("participationCount", registrations.findByStudent(student).stream()
                .filter(r -> r.getStatus() == RegistrationStatus.APPROVED
                        || r.getStatus() == RegistrationStatus.CONFIRMED)
                .count());
        return "passport";
    }

    @GetMapping("/certificates/verify/{reference}")
    public String verifyCertificate(
            @PathVariable String reference,
            Model model) {

        var certificate = certificateRepository.findByReference(reference);

        model.addAttribute("reference", reference);
        model.addAttribute("certificate", certificate.orElse(null));
        if (certificate.isPresent()) {
            model.addAttribute("qrDataUri", certificateQr.verificationQrDataUri(reference));
        }

        return "certificate-verification";
    }
}
