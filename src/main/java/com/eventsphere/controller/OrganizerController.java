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
        prepareEventForm(m,profile.getInstitution());return "event-form";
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
            @RequestParam LocalTime startTime,@RequestParam LocalTime endTime,@RequestParam String venue,@RequestParam String city,
            @RequestParam String state,@RequestParam String country,@RequestParam boolean online,@RequestParam(defaultValue="false") boolean allowExternalCollegeParticipants,@RequestParam(required=false) String meetingLink,
            @RequestParam double registrationFee,@RequestParam String rules,@RequestParam(required=false) String action,
            @RequestParam(required=false) MultipartFile poster,@RequestParam(required=false) MultipartFile brochure) throws IOException {
        User organizer=user(d);
        OrganizerProfile profile=ownership.requireApprovedOrganizer(organizer);
        Institution ownedInstitution=profile.getInstitution();
        if(ownedInstitution==null) throw new org.springframework.security.access.AccessDeniedException("Organizer institution is not assigned");
        EventCategory category = categoryId == null ? null : categories.findById(categoryId).orElse(null);
        if (category == null) {
            prepareEventForm(model,ownedInstitution);
            model.addAttribute("error", "Select a valid event category.");
            return "event-form";
        }
        if (level == EventLevel.DEPARTMENT && departmentId == null) {
            prepareEventForm(model,ownedInstitution);
            model.addAttribute("error", "Select the organizing department for a department-level event.");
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
        e.setRegistrationOpen(LocalDateTime.now());e.setRegistrationClose(registrationClose);e.setEventDate(eventDate);e.setStartTime(startTime);e.setEndTime(endTime);
        e.setVenue(venue);e.setCity(city);e.setState(state);e.setCountry(country);e.setOnline(online);e.setAllowExternalCollegeParticipants(allowExternalCollegeParticipants);e.setMeetingLink(meetingLink);
        e.setRegistrationFee(registrationFee);e.setRules(rules);e.setStatus("submit".equals(action)?EventStatus.PENDING_APPROVAL:EventStatus.DRAFT);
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
        e.setStatus(EventStatus.PENDING_APPROVAL);
        Event savedEvent = events.save(e);
        return "redirect:/organizer/events/" + savedEvent.getId() + "/success";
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
        if(e.getStatus()!=EventStatus.DRAFT && e.getStatus()!=EventStatus.REJECTED)
            throw new IllegalArgumentException("Only draft or rejected events can be edited");
        m.addAttribute("event",e);
        m.addAttribute("brochures",eventBrochures.findByEventOrderByVersionNumberDesc(e));
        brochureService.latestBrochure(e).ifPresent(b -> m.addAttribute("currentBrochure", b));
        OrganizerProfile profile=ownership.requireApprovedOrganizer(user(d));
        prepareEventForm(m,profile.getInstitution());
        return "event-edit";
    }
    @PostMapping("/events/{id}")
    public String updateEvent(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,
            @RequestParam String name,@RequestParam String shortDescription,@RequestParam String fullDescription,
            @RequestParam LocalDateTime registrationClose,@RequestParam LocalDate eventDate,
            @RequestParam LocalTime startTime,@RequestParam LocalTime endTime,@RequestParam String venue,
            @RequestParam String city,@RequestParam String state,@RequestParam String country,
            @RequestParam boolean online,@RequestParam(defaultValue="false") boolean allowExternalCollegeParticipants,@RequestParam(required=false) String meetingLink,
            @RequestParam double registrationFee,@RequestParam String rules,@RequestParam int capacity,
            @RequestParam(required=false) String action,
            @RequestParam(defaultValue="false") boolean removeBrochure,
            @RequestParam(defaultValue="false") boolean removePoster,
            @RequestParam(required=false) MultipartFile poster,@RequestParam(required=false) MultipartFile brochure) throws IOException {
        Event e=events.findById(id).orElseThrow(); ownership.requireEventOwner(user(d),e);
        if(e.getStatus()!=EventStatus.DRAFT && e.getStatus()!=EventStatus.REJECTED)
            throw new IllegalArgumentException("Only draft or rejected events can be edited");
        e.setName(name); e.setShortDescription(shortDescription); e.setFullDescription(fullDescription);
        e.setRegistrationClose(registrationClose); e.setEventDate(eventDate); e.setStartTime(startTime); e.setEndTime(endTime);
        e.setVenue(venue); e.setCity(city); e.setState(state); e.setCountry(country); e.setOnline(online);e.setAllowExternalCollegeParticipants(allowExternalCollegeParticipants);
        e.setMeetingLink(meetingLink); e.setRegistrationFee(registrationFee); e.setRules(rules); e.setCapacity(capacity);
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
        if("submit".equals(action)) e.setStatus(EventStatus.PENDING_APPROVAL);
        Event saved=events.save(e);
        if("submit".equals(action)) return "redirect:/organizer/events/"+saved.getId()+"/success";
        return "redirect:/organizer";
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
        if (e.getStatus()!=EventStatus.DRAFT && e.getStatus()!=EventStatus.REJECTED && !correctionPending)
            throw new IllegalArgumentException("Brochure can only be changed while the event is a draft, rejected, or awaiting a requested brochure correction");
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
        if (e.getStatus()!=EventStatus.DRAFT && e.getStatus()!=EventStatus.REJECTED)
            throw new IllegalArgumentException("Brochure can only be removed while the event is a draft or rejected");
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
