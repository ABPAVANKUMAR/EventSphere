package com.eventsphere.controller;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.XPService;
import com.eventsphere.service.FileStorageService;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import com.eventsphere.service.OwnershipService;
import com.eventsphere.service.CrowdPulseService;
import com.eventsphere.service.AuditLogService;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Controller @RequestMapping("/organizer")
public class OrganizerController {
    private final UserRepository users; private final EventRepository events; private final InstitutionRepository institutions;
    private final DepartmentRepository departments; private final EventCategoryRepository categories;
    private final UniversityRepository universities;
    private final RegistrationRepository registrations; private final AttendanceRepository attendance;
    private final WinnerRepository winners; private final MissionRepository missions; private final MissionCompletionRepository completions;
    private final HeroNominationRepository heroes; private final CertificateRepository certificates; private final XPService xp;
    private final OwnershipService ownership;
    private final FileStorageService fileStorage;
    private final OrganizerProfileRepository organizerProfiles;
    private final CrowdPulseService crowdPulse;
    private final com.eventsphere.service.EventQrPassService qrPasses;
    private final NotificationRepository notifications;
    private final AuditLogService auditLogs;
    private final com.eventsphere.service.BrochureService brochureService;
    private final com.eventsphere.repository.EventBrochureRepository eventBrochures;
    public OrganizerController(UserRepository users,EventRepository events,InstitutionRepository institutions,DepartmentRepository departments,
            EventCategoryRepository categories,UniversityRepository universities,RegistrationRepository registrations,AttendanceRepository attendance,WinnerRepository winners,
            MissionRepository missions,MissionCompletionRepository completions,HeroNominationRepository heroes,
            CertificateRepository certificates,XPService xp,OwnershipService ownership,
            OrganizerProfileRepository organizerProfiles, FileStorageService fileStorage,
            CrowdPulseService crowdPulse, NotificationRepository notifications, AuditLogService auditLogs, com.eventsphere.service.EventQrPassService qrPasses,
            com.eventsphere.service.BrochureService brochureService, com.eventsphere.repository.EventBrochureRepository eventBrochures){
        this.users=users;this.events=events;this.institutions=institutions;this.departments=departments;this.categories=categories;
        this.universities=universities;
        this.registrations=registrations;this.attendance=attendance;this.winners=winners;this.missions=missions;
        this.completions=completions;this.heroes=heroes;this.certificates=certificates;this.xp=xp;
        this.ownership=ownership; this.organizerProfiles=organizerProfiles; this.fileStorage=fileStorage;
        this.crowdPulse=crowdPulse;
        this.notifications=notifications; this.qrPasses=qrPasses;
        this.auditLogs=auditLogs;
        this.brochureService=brochureService; this.eventBrochures=eventBrochures;
    }
    private User user(UserDetails d){return users.findByEmail(d.getUsername()).orElseThrow();}
    @GetMapping public String dashboard(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);
        OrganizerProfile profile=ownership.requireApprovedOrganizer(u);
        var ownedEvents=events.findByOrganizer(u);
        var ownedMissions=missions.findByOrganizer(u);
        m.addAttribute("events",ownedEvents);
        m.addAttribute("missions",ownedMissions);
        m.addAttribute("missionCompletions",completions.findByMissionInOrderBySubmittedAtDesc(ownedMissions));
        m.addAttribute("registrations",registrations.findByEventIn(ownedEvents));
        m.addAttribute("liveEventCount",ownedEvents.stream().filter(e -> e.getStatus().isPublic()).count());
        m.addAttribute("pendingEventCount",ownedEvents.stream().filter(e -> e.getStatus()==EventStatus.PENDING_APPROVAL).count());
        m.addAttribute("attentionEventCount",ownedEvents.stream().filter(e -> e.getStatus()==EventStatus.DRAFT || e.getStatus()==EventStatus.REJECTED).count());
        Map<Long,String> brochureStatusByEvent=new HashMap<>();
        ownedEvents.forEach(e -> brochureService.latestBrochure(e).ifPresent(b -> brochureStatusByEvent.put(e.getId(), b.getStatus().name())));
        m.addAttribute("brochureStatusByEvent",brochureStatusByEvent);
        m.addAttribute("heroes",heroes.findByNominee_Institution(profile.getInstitution()));
        return "organizer-dashboard";
    }
    @GetMapping("/events/new") public String newEvent(@AuthenticationPrincipal UserDetails d,Model m){
        OrganizerProfile profile=ownership.requireApprovedOrganizer(user(d));
        prepareEventForm(m,profile.getInstitution());
        // Idempotency token: a double-submit/retry with the same token returns the already-created event.
        m.addAttribute("submissionToken", java.util.UUID.randomUUID().toString());
        return "event-form";
    }
    @PostMapping("/events")
    public String createEvent(@AuthenticationPrincipal UserDetails d,Model model,@RequestParam String name,@RequestParam String shortDescription,
            @RequestParam String fullDescription,@RequestParam(required=false) Long categoryId,@RequestParam EventLevel level,
            @RequestParam(required=false) Long departmentId,@RequestParam ParticipationType participationType,@RequestParam int minTeamSize,
            @RequestParam(required=false) java.util.Set<Long> eligibleInstitutionIds,
            @RequestParam(required=false) java.util.Set<Long> eligibleDepartmentIds,
            @RequestParam(required=false) java.util.Set<Long> eligibleUniversityIds,
            @RequestParam(required=false) java.util.Set<Integer> eligibleAcademicYears,
            @RequestParam(required=false) java.util.Set<String> eligibleCourses,
            @RequestParam int maxTeamSize,@RequestParam int capacity,@RequestParam LocalDateTime registrationClose,@RequestParam LocalDate eventDate,
            @RequestParam(required=false) LocalDate endDate,@RequestParam(required=false) LocalDateTime registrationOpen,
            @RequestParam LocalTime startTime,@RequestParam LocalTime endTime,@RequestParam String venue,@RequestParam String city,
            @RequestParam String state,@RequestParam String country,@RequestParam(defaultValue="false") boolean online,@RequestParam(required=false) String mode,@RequestParam(defaultValue="false") boolean allowExternalCollegeParticipants,@RequestParam(required=false) String meetingLink,
            @RequestParam double registrationFee,@RequestParam String rules,@RequestParam(required=false) String contactEmail,@RequestParam(required=false) String contactPhone,@RequestParam(required=false) String submissionToken,@RequestParam(required=false) String action,
            @RequestParam(required=false) MultipartFile poster,@RequestParam(required=false) MultipartFile brochure) throws IOException {
        User organizer=user(d);
        OrganizerProfile profile=ownership.requireApprovedOrganizer(organizer);
        Institution ownedInstitution=profile.getInstitution();
        if(ownedInstitution==null) throw new org.springframework.security.access.AccessDeniedException("Organizer institution is not assigned");
        // Duplicate-submit guard: same form token already created an event -> return it instead of creating a copy.
        if (submissionToken != null && !submissionToken.isBlank()) {
            var existing = events.findBySubmissionToken(submissionToken.trim());
            if (existing.isPresent()) {
                Event dup = existing.get();
                if (!dup.getOrganizer().getId().equals(organizer.getId()))
                    throw new org.springframework.security.access.AccessDeniedException("Submission token belongs to another organizer");
                return dup.getStatus() == EventStatus.DRAFT
                        ? "redirect:/organizer"
                        : "redirect:/organizer/events/" + dup.getId() + "/success";
            }
        }
        Mode resolvedMode = resolveMode(mode, online);
        boolean strict = !"draft".equals(action);
        String validationError = validateEventInputs(strict, name, shortDescription, level, departmentId, minTeamSize, maxTeamSize,
                capacity, registrationFee, eventDate, endDate, startTime, endTime, registrationOpen, registrationClose,
                venue, resolvedMode, meetingLink, contactEmail);
        if (validationError != null) {
            prepareEventForm(model,ownedInstitution);
            model.addAttribute("error", validationError);
            model.addAttribute("submissionToken", submissionToken);
            return "event-form";
        }
        EventCategory category = categoryId == null ? null : categories.findById(categoryId).orElse(null);
        if (category == null) {
            prepareEventForm(model,ownedInstitution);
            model.addAttribute("error", "Select a valid event category.");
            model.addAttribute("submissionToken", submissionToken);
            return "event-form";
        }
        Event e=new Event();e.setName(name);e.setShortDescription(shortDescription);e.setFullDescription(fullDescription);
        e.setCategory(category);e.setLevel(level);e.setOrganizingInstitution(ownedInstitution);
        if(departmentId!=null){
            Department department=departments.findById(departmentId).orElseThrow();
            if(!ownedInstitution.getId().equals(department.getInstitution().getId()))
                throw new org.springframework.security.access.AccessDeniedException("Department belongs to another institution");
            e.setOrganizingDepartment(department);
        }
        if (eligibleInstitutionIds != null) {
            for (Long id : eligibleInstitutionIds) {
                e.getEligibleInstitutions().add(institutions.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Select only registered eligible institutions.")));
            }
        }
        if (eligibleDepartmentIds != null) {
            for (Long id : eligibleDepartmentIds) {
                e.getEligibleDepartments().add(departments.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Select only registered eligible departments.")));
            }
        }
        if (eligibleUniversityIds != null) {
            for (Long id : eligibleUniversityIds) {
                e.getEligibleUniversities().add(universities.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Select only registered eligible universities.")));
            }
        }
        if (eligibleAcademicYears != null) {
            if (eligibleAcademicYears.stream().anyMatch(year -> year == null || year < 1 || year > 8)) {
                throw new IllegalArgumentException("Eligible academic years must be between 1 and 8.");
            }
            e.getEligibleAcademicYears().addAll(eligibleAcademicYears);
        }
        if (eligibleCourses != null) {
            eligibleCourses.stream().map(String::trim).filter(course -> !course.isEmpty())
                    .forEach(e.getEligibleCourses()::add);
        }
        e.setOrganizer(organizer);e.setParticipationType(participationType);e.setMinTeamSize(minTeamSize);e.setMaxTeamSize(maxTeamSize);e.setCapacity(capacity);
        e.setRegistrationOpen(registrationOpen != null ? registrationOpen : LocalDateTime.now());e.setRegistrationClose(registrationClose);e.setEventDate(eventDate);e.setEndDate(endDate);e.setStartTime(startTime);e.setEndTime(endTime);
        e.setVenue(venue);e.setCity(city);e.setState(state);e.setCountry(country);e.setOnline(resolvedMode.online());e.setHybrid(resolvedMode.hybrid());e.setAllowExternalCollegeParticipants(allowExternalCollegeParticipants);e.setMeetingLink(meetingLink);
        e.setRegistrationFee(registrationFee);e.setRules(rules);e.setContactEmail(contactEmail);e.setContactPhone(contactPhone);
        e.setStatus("submit".equals(action)?EventStatus.PENDING_APPROVAL:EventStatus.DRAFT);
        if ("submit".equals(action)) e.setSubmittedAt(java.time.Instant.now());
        if (submissionToken != null && !submissionToken.isBlank()) e.setSubmissionToken(submissionToken.trim());

        // Preview: validate files and render without persisting the event or storing files.
        if ("preview".equals(action)) {
            fileStorage.validatePoster(poster);
            fileStorage.validateBrochure(brochure);
            model.addAttribute("previewEvent", e);
            model.addAttribute("posterDataUri", posterDataUri(poster));
            model.addAttribute("previewBrochureName", brochure == null || brochure.isEmpty() ? null : brochure.getOriginalFilename());
            model.addAttribute("previewBrochureSizeKb", brochure == null || brochure.isEmpty() ? null : fileStorageSizeKb(brochure));
            model.addAttribute("previewReturnUrl", "/organizer/events/new");
            model.addAttribute("previewReturnLabel", "Back to Create Event form");
            return "organizer-event-preview";
        }

        e.setPosterUrl(fileStorage.storePoster(poster));
        FileStorageService.StoredFile storedBrochure=fileStorage.storeBrochureFile(brochure);
        Event savedEvent = events.save(e);
        if (storedBrochure != null) {
            EventBrochure registered = brochureService.registerUpload(savedEvent, organizer, storedBrochure);
            savedEvent = events.save(savedEvent);
            auditLogs.record(organizer,"ORGANIZER_BROCHURE_UPLOADED","EVENT_BROCHURE",registered.getId(),
                    "eventId="+savedEvent.getId()+";version="+registered.getVersionNumber()+";file="+registered.getStoredFilename());
        }

        if ("submit".equals(action)) {
            auditLogs.record(organizer,"ORGANIZER_EVENT_SUBMITTED","EVENT",savedEvent.getId(),
                    savedEvent.getName()+" ("+savedEvent.getApplicationReference()+")");
            return "redirect:/organizer/events/" + savedEvent.getId() + "/success";
        }
        return "redirect:/organizer";
    }
    @GetMapping("/events/{id}/success")
    public String eventSubmissionSuccess(
            @AuthenticationPrincipal UserDetails d,
            @PathVariable Long id,
            Model model) {

        Event event = events.findById(id).orElseThrow();
        ownership.requireEventOwner(user(d), event);

        model.addAttribute("event", event);
        return "event-submission-success";
    }
    private record Mode(boolean online, boolean hybrid) {}

    private Mode resolveMode(String mode, boolean online) {
        if (mode == null || mode.isBlank()) return new Mode(online, false);
        return switch (mode.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "hybrid" -> new Mode(true, true);
            case "online" -> new Mode(true, false);
            default -> new Mode(false, false);
        };
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }

    /** Server-side validation. Strict mode (submit/preview) enforces all required information; drafts only sanity checks. */
    private String validateEventInputs(boolean strict, String name, String shortDescription, EventLevel level, Long departmentId,
            int minTeamSize, int maxTeamSize, int capacity, double registrationFee, LocalDate eventDate, LocalDate endDate,
            LocalTime startTime, LocalTime endTime, LocalDateTime registrationOpen, LocalDateTime registrationClose,
            String venue, Mode mode, String meetingLink, String contactEmail) {
        LocalDate effectiveEnd = endDate != null ? endDate : eventDate;
        if (isBlank(name) || name.trim().length() < 3 || name.trim().length() > 120)
            return "Event title is required (3–120 characters).";
        if (strict && isBlank(shortDescription)) return "Short description is required.";
        if (shortDescription != null && shortDescription.length() > 1000)
            return "Short description must be at most 1000 characters.";
        if (level == EventLevel.DEPARTMENT && departmentId == null)
            return "Select the organizing department for a department-level event.";
        if (minTeamSize < 1) return "Minimum team size must be at least 1.";
        if (maxTeamSize < minTeamSize) return "Maximum team size must be at least the minimum team size.";
        if (capacity < 0) return "Capacity cannot be negative (0 means unlimited).";
        if (Double.isNaN(registrationFee) || registrationFee < 0) return "Registration fee cannot be negative.";
        if (effectiveEnd != null && eventDate != null && effectiveEnd.isBefore(eventDate))
            return "Event end date cannot be before the start date.";
        if (eventDate != null && effectiveEnd != null && effectiveEnd.equals(eventDate)
                && startTime != null && endTime != null && !endTime.isAfter(startTime))
            return "For a single-day event, end time must be after start time.";
        if (registrationOpen != null && registrationClose != null && !registrationOpen.isBefore(registrationClose))
            return "Registration opening must be before the registration deadline.";
        if (registrationClose != null && effectiveEnd != null && registrationClose.toLocalDate().isAfter(effectiveEnd))
            return "Registration deadline cannot be after the event end date.";
        if (strict) {
            if ((!mode.online() || mode.hybrid()) && isBlank(venue))
                return "Venue is required for offline and hybrid events.";
            if (mode.online() && isBlank(meetingLink))
                return "Meeting link is required for online and hybrid events.";
            if (!isBlank(contactEmail) && !contactEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
                return "Contact email is not a valid email address.";
        }
        return null;
    }

    private String validateStoredEvent(Event e) {
        Mode mode = new Mode(e.isOnline(), e.isHybrid());
        return validateEventInputs(true, e.getName(), e.getShortDescription(), e.getLevel(),
                e.getOrganizingDepartment() != null ? e.getOrganizingDepartment().getId() : null,
                e.getMinTeamSize(), e.getMaxTeamSize(), e.getCapacity(), e.getRegistrationFee(),
                e.getEventDate(), e.getEndDate(), e.getStartTime(), e.getEndTime(),
                e.getRegistrationOpen(), e.getRegistrationClose(), e.getVenue(), mode, e.getMeetingLink(), e.getContactEmail());
    }

    private String posterDataUri(MultipartFile poster) throws IOException {
        if (poster == null || poster.isEmpty()) return null;
        String type = poster.getContentType() == null ? "image/png" : poster.getContentType();
        return "data:" + type + ";base64," + java.util.Base64.getEncoder().encodeToString(poster.getBytes());
    }

    private long fileStorageSizeKb(MultipartFile file) {
        return Math.max(1, file.getSize() / 1024);
    }

    private boolean isEditableStatus(EventStatus status) {
        return status == EventStatus.DRAFT || status == EventStatus.REJECTED
                || status == EventStatus.REQUIRES_MODIFICATION || status == EventStatus.POSTPONED;
    }

    private boolean isSubmittableStatus(EventStatus status) {
        return isEditableStatus(status);
    }
    private void prepareEventForm(Model model,Institution ownedInstitution){
        model.addAttribute("institutions",institutions.findAll());model.addAttribute("departments",departments.findAll());
        model.addAttribute("organizingDepartments",departments.findAll().stream()
                .filter(department -> ownedInstitution.getId().equals(department.getInstitution().getId())).toList());
        model.addAttribute("organizingInstitution",ownedInstitution);
        model.addAttribute("universities",universities.findAll());
        model.addAttribute("categories",categories.findAll());model.addAttribute("levels",EventLevel.values());
    }
    @PostMapping("/events/{id}/submit")
    public String submit(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Event e=events.findById(id).orElseThrow();
        ownership.requireEventOwner(user(d),e);
        if (!isSubmittableStatus(e.getStatus()))
            throw new IllegalArgumentException("This event cannot be submitted from its current status ("+e.getStatus()+"). It may already be submitted or approved.");
        String validationError = validateStoredEvent(e);
        if (validationError != null) throw new IllegalArgumentException(validationError);
        e.setStatus(EventStatus.PENDING_APPROVAL);
        e.setSubmittedAt(java.time.Instant.now());
        e.setReviewNote(null);
        e.setRejectionReason(null);
        Event savedEvent = events.save(e);
        auditLogs.record(user(d),"ORGANIZER_EVENT_SUBMITTED","EVENT",savedEvent.getId(),
                savedEvent.getName()+" ("+savedEvent.getApplicationReference()+")");
        return "redirect:/organizer/events/" + savedEvent.getId() + "/success";
    }

    @GetMapping("/events") public String myEvents(@AuthenticationPrincipal UserDetails d,
            @RequestParam(required=false) String filter, Model m){
        OrganizerProfile profile=ownership.requireApprovedOrganizer(user(d));
        List<Event> all=events.findByOrganizer(user(d)).stream()
                .sorted(java.util.Comparator.comparing(Event::getCreatedAt, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())).reversed())
                .toList();
        Map<Long,String> brochureStatusByEvent=new HashMap<>();
        Map<Long,EventBrochure> brochureByEvent=new HashMap<>();
        all.forEach(e -> brochureService.latestBrochure(e).ifPresent(b -> {
            brochureStatusByEvent.put(e.getId(), b.getStatus().name());
            brochureByEvent.put(e.getId(), b);
        }));
        String selected = filter == null || filter.isBlank() ? "all" : filter.trim().toLowerCase(java.util.Locale.ROOT);
        java.util.function.Predicate<Event> matches = e -> switch (selected) {
            case "draft" -> e.getStatus() == EventStatus.DRAFT;
            case "pending" -> e.getStatus() == EventStatus.PENDING_APPROVAL
                    && !"CORRECTION_REQUESTED".equals(brochureStatusByEvent.get(e.getId()));
            case "approved" -> e.getStatus() == EventStatus.APPROVED;
            case "published" -> e.getStatus() == EventStatus.PUBLISHED
                    || e.getStatus() == EventStatus.REGISTRATION_OPEN || e.getStatus() == EventStatus.REGISTRATION_CLOSED;
            case "modification" -> e.getStatus() == EventStatus.REQUIRES_MODIFICATION
                    || (e.getStatus() == EventStatus.PENDING_APPROVAL && "CORRECTION_REQUESTED".equals(brochureStatusByEvent.get(e.getId())));
            case "postponed" -> e.getStatus() == EventStatus.POSTPONED;
            case "rejected" -> e.getStatus() == EventStatus.REJECTED;
            default -> true;
        };
        Map<String,Long> counts=new HashMap<>();
        for (String key : java.util.List.of("all","draft","pending","approved","published","modification","postponed","rejected")) {
            counts.put(key, all.stream().filter(ev -> {
                String s = key;
                return switch (s) {
                    case "draft" -> ev.getStatus() == EventStatus.DRAFT;
                    case "pending" -> ev.getStatus() == EventStatus.PENDING_APPROVAL && !"CORRECTION_REQUESTED".equals(brochureStatusByEvent.get(ev.getId()));
                    case "approved" -> ev.getStatus() == EventStatus.APPROVED;
                    case "published" -> ev.getStatus() == EventStatus.PUBLISHED || ev.getStatus() == EventStatus.REGISTRATION_OPEN || ev.getStatus() == EventStatus.REGISTRATION_CLOSED;
                    case "modification" -> ev.getStatus() == EventStatus.REQUIRES_MODIFICATION || (ev.getStatus() == EventStatus.PENDING_APPROVAL && "CORRECTION_REQUESTED".equals(brochureStatusByEvent.get(ev.getId())));
                    case "postponed" -> ev.getStatus() == EventStatus.POSTPONED;
                    case "rejected" -> ev.getStatus() == EventStatus.REJECTED;
                    default -> true;
                };
            }).count());
        }
        m.addAttribute("events", all.stream().filter(matches).toList());
        m.addAttribute("filterCounts", counts);
        m.addAttribute("selectedFilter", selected);
        m.addAttribute("brochureStatusByEvent", brochureStatusByEvent);
        m.addAttribute("brochureByEvent", brochureByEvent);
        return "organizer-events";
    }

    @GetMapping("/brochures") public String organizerBrochures(@AuthenticationPrincipal UserDetails d, Model m){
        ownership.requireApprovedOrganizer(user(d));
        List<Event> all=events.findByOrganizer(user(d)).stream()
                .sorted(java.util.Comparator.comparing(Event::getCreatedAt, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())).reversed())
                .toList();
        Map<Long,EventBrochure> brochureByEvent=new HashMap<>();
        all.forEach(e -> brochureService.latestBrochure(e).ifPresent(b -> brochureByEvent.put(e.getId(), b)));
        m.addAttribute("events", all);
        m.addAttribute("brochureByEvent", brochureByEvent);
        return "organizer-brochures";
    }

    @GetMapping("/notifications") public String organizerNotifications(@AuthenticationPrincipal UserDetails d, Model m){
        m.addAttribute("notifications", notifications.findByRecipientOrderByCreatedAtDesc(user(d)));
        return "organizer-notifications";
    }
    @PostMapping("/notifications/{id}/read") public String markOrganizerNotificationRead(
            @AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Notification n=notifications.findById(id).orElseThrow();
        if (!n.getRecipient().getId().equals(user(d).getId()))
            throw new org.springframework.security.access.AccessDeniedException("Notification belongs to another user");
        n.setReadFlag(true); notifications.save(n);
        return "redirect:/organizer/notifications";
    }

    @GetMapping("/profile") public String organizerProfile(@AuthenticationPrincipal UserDetails d, Model m){
        User u=user(d);
        m.addAttribute("user", u);
        organizerProfiles.findByUser(u).ifPresent(p -> m.addAttribute("organizerProfile", p));
        return "organizer-profile";
    }
    @PostMapping("/profile") public String updateOrganizerProfile(@AuthenticationPrincipal UserDetails d,
            @RequestParam String fullName,@RequestParam(required=false) String phone, RedirectAttributes flash){
        User u=user(d);
        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("Full name is required.");
        u.setFullName(fullName.trim()); u.setPhone(phone);
        users.save(u);
        flash.addFlashAttribute("success","Profile updated.");
        return "redirect:/organizer/profile";
    }
@GetMapping("/events/{id}/registrations")
    public String registrations(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,Model m){
        Event e=events.findById(id).orElseThrow();ownership.requireEventOwner(user(d),e);
        Map<Long,Attendance> attendanceByStudent=new HashMap<>();
        attendance.findByEvent(e).forEach(record -> attendanceByStudent.put(record.getStudent().getId(),record));
        m.addAttribute("event",e);m.addAttribute("registrations",registrations.findByEvent(e));
        m.addAttribute("attendanceByStudent",attendanceByStudent);
        return "attendance";
    }
@GetMapping("/events/{id}/analytics")
public String analytics(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,Model m){
    Event event=events.findById(id).orElseThrow();
    ownership.requireEventOwner(user(d),event);
    m.addAttribute("event",event);
    m.addAttribute("pulse",crowdPulse.forEvent(event));
    return "crowd-pulse";
}
    @PostMapping("/registrations/{id}/approve")
    public String approveRegistration(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Registration r=registrations.findById(id).orElseThrow();
        ownership.requireEventOwner(user(d),r.getEvent());
        if(r.getStatus()!=RegistrationStatus.PENDING)
            throw new IllegalArgumentException("Only pending registrations can be approved");
        r.setStatus(RegistrationStatus.APPROVED);registrations.save(r);
        return "redirect:/organizer/events/"+r.getEvent().getId()+"/registrations";
    }
    @PostMapping("/events/{id}/attendance/scan")
    @Transactional
    public String scanQrPass(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,
                             @RequestParam String passCode,RedirectAttributes flash){
        Event e=events.findById(id).orElseThrow();ownership.requireEventOwner(user(d),e);
        String back="/organizer/events/"+id+"/registrations";
        try {
            if(!qrPasses.verify(passCode)) throw new IllegalArgumentException("Invalid event pass code.");
            String reference=qrPasses.referenceOf(passCode);
            Registration registration=registrations.findByReference(reference)
                    .orElseThrow(() -> new IllegalArgumentException("No registration found for this pass."));
            if(!registration.getEvent().getId().equals(e.getId()))
                throw new IllegalArgumentException("This pass belongs to a different event.");
            if(registration.getStatus()!=RegistrationStatus.CONFIRMED
                    && registration.getStatus()!=RegistrationStatus.APPROVED)
                throw new IllegalArgumentException("Only confirmed participants can check in with a QR pass.");
            User s=registration.getStudent();
            Attendance a=attendance.findByEventAndStudent(e,s).orElse(null);
            if(a!=null && a.isPresent()){
                flash.addFlashAttribute("message","Already checked in: "+s.getFullName()+" at "+a.getMarkedAt());
                return "redirect:"+back;
            }
            if(a==null){ a=new Attendance(); a.setEvent(e); a.setStudent(s); }
            a.setPresent(true); a.setMarkedAt(java.time.Instant.now());
            a=attendance.save(a);
            xp.award(s,50,"Verified event attendance","attendance-"+e.getId()+"-"+s.getId());
            auditLogs.record(user(d),"ORGANIZER_QR_CHECKIN","ATTENDANCE",a.getId(),
                    "eventId="+e.getId()+";studentId="+s.getId()+";reference="+reference);
            notifyStudent(s,"Attendance confirmed for "+e.getName()+".");
            flash.addFlashAttribute("message","Checked in: "+s.getFullName());
            return "redirect:"+back;
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error",ex.getMessage());
            return "redirect:"+back;
        }
    }
    @PostMapping("/attendance")
    @Transactional
    public String attendance(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam Long studentId,@RequestParam boolean present){
        Event e=events.findById(eventId).orElseThrow();ownership.requireEventOwner(user(d),e);
        User s=users.findById(studentId).orElseThrow();
        Registration registration=registrations.findByEventAndStudent(e,s)
                .orElseThrow(() -> new IllegalArgumentException("Student is not registered for this event"));
        if(registration.getStatus()!=RegistrationStatus.CONFIRMED
                && registration.getStatus()!=RegistrationStatus.APPROVED)
            throw new IllegalArgumentException("Only confirmed participants can have attendance recorded");
        Attendance a=attendance.findByEventAndStudent(e,s).orElse(new Attendance());
        boolean wasPresent=a.isPresent();
        a.setEvent(e);a.setStudent(s);a.setPresent(present);a.setMarkedAt(java.time.Instant.now());
        a=attendance.save(a);
        if(present){ xp.award(s,50,"Verified event attendance","attendance-"+e.getId()+"-"+s.getId());
            if(!wasPresent) notifyStudent(s,"Attendance confirmed for "+e.getName()+"."); }
        auditLogs.record(user(d),present?"ORGANIZER_ATTENDANCE_MARKED_PRESENT":"ORGANIZER_ATTENDANCE_MARKED_ABSENT",
                "ATTENDANCE",a.getId(),"eventId="+e.getId()+";studentId="+s.getId());
        return "redirect:/organizer/events/"+eventId+"/registrations";
    }
    @Transactional
    @PostMapping("/winners")
    public String winner(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam Long studentId,@RequestParam String place){
        Event event=events.findById(eventId).orElseThrow();ownership.requireEventOwner(user(d),event);
        User student=users.findById(studentId).orElseThrow();
        if(!attendance.findByEventAndStudent(event,student).map(Attendance::isPresent).orElse(false))
            throw new IllegalArgumentException("Only participants with verified attendance can be declared winners");
        if(place==null || place.isBlank() || place.length()>80)
            throw new IllegalArgumentException("Winner place must contain 1 to 80 characters");
        Winner w=new Winner();w.setEvent(event);w.setStudent(student);w.setPlace(place.trim());w=winners.save(w);
        auditLogs.record(user(d),"ORGANIZER_WINNER_ISSUED","WINNER",w.getId(),
                "eventId="+event.getId()+";studentId="+student.getId()+";place="+w.getPlace());
        return "redirect:/organizer/events/"+event.getId()+"/registrations";
    }
    @PostMapping("/missions")
    public String mission(@AuthenticationPrincipal UserDetails d,@RequestParam String title,@RequestParam String description,@RequestParam int xpReward,@RequestParam LocalDateTime deadline){
        ownership.requireApprovedOrganizer(user(d));
        if(title==null || title.isBlank() || title.length()>255
                || description==null || description.isBlank() || description.length()>5000)
            throw new IllegalArgumentException("Mission title and description are required and must be within their length limits");
        if(xpReward<=0) throw new IllegalArgumentException("Mission XP reward must be positive");
        if(deadline==null || !deadline.isAfter(LocalDateTime.now()))
            throw new IllegalArgumentException("Mission deadline must be in the future");
        Mission m=new Mission();m.setTitle(title.trim());m.setDescription(description.trim());m.setXpReward(xpReward);m.setDeadline(deadline.atZone(java.time.ZoneId.systemDefault()).toInstant());m.setOrganizer(user(d));m.setPublished(true);missions.save(m);return "redirect:/organizer";
    }
    @PostMapping("/missions/{id}/completions/{completionId}/approve")
    @Transactional
    public String approveMission(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,@PathVariable Long completionId){
        User organizer=user(d);
        ownership.requireApprovedOrganizer(organizer);
        MissionCompletion c=completions.findById(completionId).orElseThrow();
        if (!c.getMission().getOrganizer().getId().equals(organizer.getId()))
            throw new org.springframework.security.access.AccessDeniedException("Mission belongs to another organizer");
        if (!c.getMission().getId().equals(id)) throw new IllegalArgumentException("Completion does not belong to the mission");
        if(c.getStatus()!=CompletionStatus.PENDING)
            throw new IllegalArgumentException("Only pending mission submissions can be approved");
        c.setStatus(CompletionStatus.APPROVED);
        c.setReviewComment("Approved");
        completions.save(c);
        xp.award(c.getStudent(),c.getMission().getXpReward(),"Mission completed: "+c.getMission().getTitle(),"mission-"+c.getMission().getId()+"-"+c.getStudent().getId());
        notifyStudent(c.getStudent(),"Your submission for \""+c.getMission().getTitle()+"\" was approved. You earned "
                +c.getMission().getXpReward()+" XP.");
        return "redirect:/organizer";
    }
    @PostMapping("/missions/{id}/completions/{completionId}/reject")
    @Transactional
    public String rejectMission(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,
                                 @PathVariable Long completionId,@RequestParam(required=false) String reason){
        User organizer=user(d);
        ownership.requireApprovedOrganizer(organizer);
        MissionCompletion completion=completions.findById(completionId).orElseThrow();
        if(!completion.getMission().getOrganizer().getId().equals(organizer.getId()))
            throw new org.springframework.security.access.AccessDeniedException("Mission belongs to another organizer");
        if(!completion.getMission().getId().equals(id))
            throw new IllegalArgumentException("Completion does not belong to the mission");
        if(completion.getStatus()!=CompletionStatus.PENDING)
            throw new IllegalArgumentException("Only pending mission submissions can be rejected");
        if(reason!=null && reason.length()>2000)
            throw new IllegalArgumentException("Review comment cannot exceed 2000 characters");
        completion.setStatus(CompletionStatus.REJECTED);
        completion.setReviewComment(reason==null || reason.isBlank()?"Please review the submission and try again.":reason.trim());
        completions.save(completion);
        notifyStudent(completion.getStudent(),"Your submission for \""+completion.getMission().getTitle()
                +"\" was not approved. You may revise it before the deadline.");
        return "redirect:/organizer";
    }
    @PostMapping("/heroes/{id}/approve")
    @Transactional
    public String approveHero(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        User organizer=user(d);
        OrganizerProfile profile=ownership.requireApprovedOrganizer(organizer);
        HeroNomination nomination=heroes.findById(id).orElseThrow();
        if(nomination.getNominee().getInstitution()==null
                || !profile.getInstitution().getId().equals(nomination.getNominee().getInstitution().getId()))
            throw new org.springframework.security.access.AccessDeniedException("Nomination belongs to another institution");
        if(nomination.getStatus()!=NominationStatus.PENDING)
            throw new IllegalArgumentException("Only pending nominations can be approved");
        nomination.setStatus(NominationStatus.APPROVED);
        heroes.save(nomination);
        xp.award(nomination.getNominee(),100,"Hidden Hero recognition","hero-"+nomination.getId());
        notifyStudent(nomination.getNominator(),"Your Hidden Hero nomination was approved.");
        return "redirect:/organizer";
    }
    @PostMapping("/heroes/{id}/reject")
    @Transactional
    public String rejectHero(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,
                             @RequestParam(required=false) String reason){
        User organizer=user(d);
        OrganizerProfile profile=ownership.requireApprovedOrganizer(organizer);
        HeroNomination nomination=heroes.findById(id).orElseThrow();
        if(nomination.getNominee().getInstitution()==null
                || !profile.getInstitution().getId().equals(nomination.getNominee().getInstitution().getId()))
            throw new org.springframework.security.access.AccessDeniedException("Nomination belongs to another institution");
        if(nomination.getStatus()!=NominationStatus.PENDING)
            throw new IllegalArgumentException("Only pending nominations can be rejected");
        if(reason!=null && reason.length()>2000)
            throw new IllegalArgumentException("Review comment cannot exceed 2000 characters");
        nomination.setStatus(NominationStatus.REJECTED);
        nomination.setReviewComment(reason==null?null:reason.trim());
        heroes.save(nomination);
        notifyStudent(nomination.getNominator(),"Your Hidden Hero nomination was not approved.");
        return "redirect:/organizer";
    }
    @PostMapping("/certificates")
    @Transactional
    public String certificate(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam Long studentId,@RequestParam String type){
        Event event=events.findById(eventId).orElseThrow();ownership.requireEventOwner(user(d),event);
        User student=users.findById(studentId).orElseThrow();
        if(!attendance.findByEventAndStudent(event,student).map(Attendance::isPresent).orElse(false))
            throw new IllegalArgumentException("Certificates can only be issued after verified attendance");
        if(type==null || type.isBlank() || type.length()>80)
            throw new IllegalArgumentException("Certificate type must contain 1 to 80 characters");
        if(certificates.existsByEventAndStudentAndType(event,student,type.trim()))
            throw new IllegalArgumentException("This certificate has already been issued");
        Certificate certificate=new Certificate();
        certificate.setEvent(event);
        certificate.setStudent(student);
        certificate.setType(type.trim());
        certificate.setIssuedBy(user(d).getFullName()+" <"+user(d).getEmail()+">");
        certificate.setReference("CERT-"+UUID.randomUUID().toString().substring(0,10).toUpperCase());
        certificate=certificates.save(certificate);
        notifyStudent(student,"Certificate issued: "+certificate.getType()+" for "+event.getName()+". Open your Certificate Centre to download it.");
        auditLogs.record(user(d),"ORGANIZER_CERTIFICATE_ISSUED","CERTIFICATE",certificate.getId(),
                "eventId="+event.getId()+";studentId="+student.getId()+";type="+certificate.getType());
        return "redirect:/organizer/events/"+event.getId()+"/registrations";
    }
    @GetMapping("/events/{id}/edit")
    public String editEvent(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,Model m){
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        if(!isEditableStatus(e.getStatus()))
            throw new IllegalArgumentException("Only draft, rejected, modification-requested or postponed events can be edited");
        m.addAttribute("event",e);
        m.addAttribute("brochures",eventBrochures.findByEventOrderByVersionNumberDesc(e));
        brochureService.latestBrochure(e).ifPresent(b -> m.addAttribute("currentBrochure", b));
        OrganizerProfile profile=ownership.requireApprovedOrganizer(user(d));
        prepareEventForm(m,profile.getInstitution());
        return "event-edit";
    }
    @PostMapping("/events/{id}")
    public String updateEvent(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,Model m,
            @RequestParam String name,@RequestParam String shortDescription,@RequestParam String fullDescription,
            @RequestParam LocalDateTime registrationClose,@RequestParam LocalDate eventDate,
            @RequestParam(required=false) LocalDate endDate,@RequestParam(required=false) LocalDateTime registrationOpen,
            @RequestParam LocalTime startTime,@RequestParam LocalTime endTime,@RequestParam String venue,
            @RequestParam String city,@RequestParam String state,@RequestParam String country,
            @RequestParam(defaultValue="false") boolean online,@RequestParam(required=false) String mode,@RequestParam(defaultValue="false") boolean allowExternalCollegeParticipants,@RequestParam(required=false) String meetingLink,
            @RequestParam double registrationFee,@RequestParam String rules,@RequestParam int capacity,
            @RequestParam(required=false) String contactEmail,@RequestParam(required=false) String contactPhone,
            @RequestParam(required=false) String action,
            @RequestParam(defaultValue="false") boolean removeBrochure,
            @RequestParam(defaultValue="false") boolean removePoster,
            @RequestParam(required=false) MultipartFile poster,@RequestParam(required=false) MultipartFile brochure) throws IOException {
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        if(!isEditableStatus(e.getStatus()))
            throw new IllegalArgumentException("Only draft, rejected, modification-requested or postponed events can be edited");
        Mode resolvedMode = resolveMode(mode, online);
        boolean strict = !"draft".equals(action);
        String validationError = validateEventInputs(strict, name, shortDescription, e.getLevel(),
                e.getOrganizingDepartment() != null ? e.getOrganizingDepartment().getId() : null,
                e.getMinTeamSize(), e.getMaxTeamSize(), capacity, registrationFee, eventDate, endDate,
                startTime, endTime, registrationOpen, registrationClose, venue, resolvedMode, meetingLink, contactEmail);
        if (validationError != null) {
            throw new IllegalArgumentException(validationError);
        }
        if ("preview".equals(action)) {
            fileStorage.validatePoster(poster);
            fileStorage.validateBrochure(brochure);
            Event copy = copyForPreview(e, name, shortDescription, fullDescription, registrationClose, registrationOpen,
                    eventDate, endDate, startTime, endTime, venue, city, state, country, resolvedMode,
                    allowExternalCollegeParticipants, meetingLink, registrationFee, rules, capacity, contactEmail, contactPhone);
            m.addAttribute("previewEvent", copy);
            m.addAttribute("posterDataUri", posterDataUri(poster));
            m.addAttribute("previewBrochureName", brochure == null || brochure.isEmpty() ? currentBrochureName(e) : brochure.getOriginalFilename());
            m.addAttribute("previewBrochureSizeKb", brochure == null || brochure.isEmpty() ? currentBrochureSizeKb(e) : fileStorageSizeKb(brochure));
            m.addAttribute("previewReturnUrl", "/organizer/events/" + e.getId() + "/edit");
            m.addAttribute("previewReturnLabel", "Back to Edit Event form");
            return "organizer-event-preview";
        }
        e.setName(name); e.setShortDescription(shortDescription); e.setFullDescription(fullDescription);
        e.setRegistrationClose(registrationClose); e.setRegistrationOpen(registrationOpen != null ? registrationOpen : e.getRegistrationOpen());
        e.setEventDate(eventDate); e.setEndDate(endDate); e.setStartTime(startTime); e.setEndTime(endTime);
        e.setVenue(venue); e.setCity(city); e.setState(state); e.setCountry(country); e.setOnline(resolvedMode.online()); e.setHybrid(resolvedMode.hybrid()); e.setAllowExternalCollegeParticipants(allowExternalCollegeParticipants);
        e.setMeetingLink(meetingLink); e.setRegistrationFee(registrationFee); e.setRules(rules); e.setCapacity(capacity);
        e.setContactEmail(contactEmail); e.setContactPhone(contactPhone);
        String newPoster=fileStorage.storePoster(poster);
        if(newPoster!=null) e.setPosterUrl(newPoster);
        else if(removePoster) e.setPosterUrl(null);
        FileStorageService.StoredFile storedBrochure=fileStorage.storeBrochureFile(brochure);
        if (storedBrochure != null) {
            EventBrochure registered = brochureService.registerUpload(e, user(d), storedBrochure);
            auditLogs.record(user(d),"ORGANIZER_BROCHURE_UPLOADED","EVENT_BROCHURE",registered.getId(),
                    "eventId="+e.getId()+";version="+registered.getVersionNumber()+";file="+registered.getStoredFilename());
        } else if (removeBrochure) {
            if (brochureService.removeCurrent(e))
                auditLogs.record(user(d),"ORGANIZER_BROCHURE_REMOVED","EVENT",e.getId(),e.getName());
        }
        if("submit".equals(action)) {
            e.setStatus(EventStatus.PENDING_APPROVAL);
            e.setSubmittedAt(java.time.Instant.now());
            e.setReviewNote(null); e.setRejectionReason(null);
        }
        Event saved=events.save(e);
        if("submit".equals(action)) {
            auditLogs.record(user(d),"ORGANIZER_EVENT_SUBMITTED","EVENT",saved.getId(),
                    saved.getName()+" ("+saved.getApplicationReference()+")");
            return "redirect:/organizer/events/"+saved.getId()+"/success";
        }
        return "redirect:/organizer";
    }

    private String currentBrochureName(Event e) {
        return brochureService.latestBrochure(e).map(EventBrochure::getOriginalFilename).orElse(null);
    }
    private Long currentBrochureSizeKb(Event e) {
        return brochureService.latestBrochure(e).map(b -> Math.max(1, b.getFileSize() / 1024)).orElse(null);
    }
    private Event copyForPreview(Event src, String name, String shortDescription, String fullDescription,
            LocalDateTime registrationClose, LocalDateTime registrationOpen, LocalDate eventDate, LocalDate endDate,
            LocalTime startTime, LocalTime endTime, String venue, String city, String state, String country,
            Mode mode, boolean allowExternal, String meetingLink, double fee, String rules, int capacity,
            String contactEmail, String contactPhone) {
        Event c = new Event();
        c.setId(src.getId()); c.setName(name); c.setShortDescription(shortDescription); c.setFullDescription(fullDescription);
        c.setCategory(src.getCategory()); c.setLevel(src.getLevel());
        c.setOrganizingInstitution(src.getOrganizingInstitution()); c.setOrganizingDepartment(src.getOrganizingDepartment());
        c.setOrganizer(src.getOrganizer()); c.setParticipationType(src.getParticipationType());
        c.setMinTeamSize(src.getMinTeamSize()); c.setMaxTeamSize(src.getMaxTeamSize()); c.setCapacity(capacity);
        c.setRegistrationOpen(registrationOpen != null ? registrationOpen : src.getRegistrationOpen());
        c.setRegistrationClose(registrationClose); c.setEventDate(eventDate); c.setEndDate(endDate);
        c.setStartTime(startTime); c.setEndTime(endTime); c.setVenue(venue); c.setCity(city); c.setState(state); c.setCountry(country);
        c.setOnline(mode.online()); c.setHybrid(mode.hybrid()); c.setAllowExternalCollegeParticipants(allowExternal);
        c.setMeetingLink(meetingLink); c.setRegistrationFee(fee); c.setRules(rules);
        c.setContactEmail(contactEmail); c.setContactPhone(contactPhone);
        c.setPosterUrl(src.getPosterUrl()); c.setBrochureUrl(src.getBrochureUrl()); c.setStatus(src.getStatus());
        return c;
    }
    @GetMapping("/events/{id}/brochure")
    public String brochureManage(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,Model m){
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        m.addAttribute("event",e);
        m.addAttribute("brochures",eventBrochures.findByEventOrderByVersionNumberDesc(e));
        brochureService.latestBrochure(e).ifPresent(b -> m.addAttribute("currentBrochure", b));
        return "event-brochure";
    }
    @PostMapping("/events/{id}/brochure") @Transactional
    public String uploadBrochure(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,
            @RequestParam MultipartFile brochure, RedirectAttributes flash) throws IOException {
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        var latest = brochureService.latestBrochure(e);
        boolean correctionPending = latest.map(b -> b.getStatus()==BrochureStatus.CORRECTION_REQUESTED).orElse(false);
        if (!isEditableStatus(e.getStatus()) && !correctionPending)
            throw new IllegalArgumentException("Brochure can only be changed while the event is editable (draft, rejected, modification-requested or postponed) or awaiting a requested brochure correction");
        if (brochure==null || brochure.isEmpty())
            throw new IllegalArgumentException("Choose a brochure file to upload");
        FileStorageService.StoredFile stored=fileStorage.storeBrochureFile(brochure);
        EventBrochure registered=brochureService.registerUpload(e,user(d),stored);
        events.save(e);
        auditLogs.record(user(d),"ORGANIZER_BROCHURE_UPLOADED","EVENT_BROCHURE",registered.getId(),
                "eventId="+e.getId()+";version="+registered.getVersionNumber()+";file="+registered.getStoredFilename());
        flash.addFlashAttribute("success","Brochure version "+registered.getVersionNumber()+" uploaded and awaiting admin review.");
        return "redirect:/organizer/events/"+id+"/brochure";
    }
    @PostMapping("/events/{id}/brochure/remove") @Transactional
    public String removeBrochure(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,RedirectAttributes flash){
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        if (!isEditableStatus(e.getStatus()))
            throw new IllegalArgumentException("Brochure can only be removed while the event is draft, rejected, modification-requested or postponed");
        if (brochureService.removeCurrent(e)) {
            events.save(e);
            auditLogs.record(user(d),"ORGANIZER_BROCHURE_REMOVED","EVENT",e.getId(),e.getName());
            flash.addFlashAttribute("success","Brochure removed. Your place/file history is kept for audit.");
        } else {
            e.setBrochureUrl(null); events.save(e);
            flash.addFlashAttribute("success","Brochure removed.");
        }
        return "redirect:/organizer/events/"+id+"/brochure";
    }
    @PostMapping("/events/{id}/publish")
    public String publishEvent(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        return transition(d,id,EventStatus.PUBLISHED,java.util.Set.of(EventStatus.APPROVED),
                "Only admin-approved events can be published by the organizer");
    }
    @PostMapping("/events/{id}/open-registration")
    public String openRegistration(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        return transition(d,id,EventStatus.REGISTRATION_OPEN,java.util.Set.of(EventStatus.APPROVED,EventStatus.PUBLISHED),
                "Registration can only be opened for approved or published events");
    }
    @PostMapping("/events/{id}/close-registration")
    public String closeRegistration(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        return transition(d,id,EventStatus.REGISTRATION_CLOSED,
                java.util.Set.of(EventStatus.APPROVED,EventStatus.PUBLISHED,EventStatus.REGISTRATION_OPEN),
                "Registration can only be closed for an open event");
    }
    @PostMapping("/events/{id}/complete")
    public String completeEvent(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        return transition(d,id,EventStatus.COMPLETED,
                java.util.Set.of(EventStatus.APPROVED,EventStatus.PUBLISHED,EventStatus.REGISTRATION_OPEN,EventStatus.REGISTRATION_CLOSED),
                "Only a live event can be marked completed");
    }
    @PostMapping("/events/{id}/cancel")
    public String cancelEvent(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        if(e.getStatus()==EventStatus.COMPLETED || e.getStatus()==EventStatus.CANCELLED)
            throw new IllegalArgumentException("This event can no longer be cancelled");
        e.setStatus(EventStatus.CANCELLED); events.save(e);
        return "redirect:/organizer";
    }
    private String transition(UserDetails d,Long id,EventStatus target,java.util.Set<EventStatus> allowed,String message){
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        if(!allowed.contains(e.getStatus())) throw new IllegalArgumentException(message);
        e.setStatus(target); events.save(e);
        return "redirect:/organizer";
    }
    private void notifyStudent(User student,String message){
        Notification notification=new Notification();
        notification.setRecipient(student);
        notification.setMessage(message);
        notifications.save(notification);
    }
}
