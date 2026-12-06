package com.eventsphere.controller;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import com.eventsphere.service.XPService;
import com.eventsphere.service.CloudinaryUploadService;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import com.eventsphere.service.OwnershipService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.UUID;

@Controller @RequestMapping("/organizer")
public class OrganizerController {
    private final UserRepository users; private final EventRepository events; private final InstitutionRepository institutions;
    private final DepartmentRepository departments; private final EventCategoryRepository categories;
    private final RegistrationRepository registrations; private final AttendanceRepository attendance;
    private final WinnerRepository winners; private final MissionRepository missions; private final MissionCompletionRepository completions;
    private final HeroNominationRepository heroes; private final CertificateRepository certificates; private final XPService xp;
    private final OwnershipService ownership;
    private final CloudinaryUploadService cloudinaryUploads;
    private final OrganizerProfileRepository organizerProfiles;
    public OrganizerController(UserRepository users,EventRepository events,InstitutionRepository institutions,DepartmentRepository departments,
            EventCategoryRepository categories,RegistrationRepository registrations,AttendanceRepository attendance,WinnerRepository winners,
            MissionRepository missions,MissionCompletionRepository completions,HeroNominationRepository heroes,
            CertificateRepository certificates,XPService xp,OwnershipService ownership,
            OrganizerProfileRepository organizerProfiles, CloudinaryUploadService cloudinaryUploads){
        this.users=users;this.events=events;this.institutions=institutions;this.departments=departments;this.categories=categories;
        this.registrations=registrations;this.attendance=attendance;this.winners=winners;this.missions=missions;
        this.completions=completions;this.heroes=heroes;this.certificates=certificates;this.xp=xp;
        this.ownership=ownership; this.organizerProfiles=organizerProfiles; this.cloudinaryUploads=cloudinaryUploads;
    }
    private User user(UserDetails d){return users.findByEmail(d.getUsername()).orElseThrow();}
    @GetMapping public String dashboard(@AuthenticationPrincipal UserDetails d,Model m){
        User u=user(d);m.addAttribute("events",events.findByOrganizer(u));m.addAttribute("missions",missions.findByOrganizer(u));
        var ownedEvents=events.findByOrganizer(u);
        m.addAttribute("registrations",registrations.findAll().stream()
                .filter(r -> ownedEvents.stream().anyMatch(e -> e.getId().equals(r.getEvent().getId()))).toList());
        m.addAttribute("heroes",java.util.List.of());return "organizer-dashboard";
    }
    @GetMapping("/events/new") public String newEvent(Model m){
        prepareEventForm(m);return "event-form";
    }
    @PostMapping("/events")
    public String createEvent(@AuthenticationPrincipal UserDetails d,Model model,@RequestParam String name,@RequestParam String shortDescription,
            @RequestParam String fullDescription,@RequestParam(required=false) Long categoryId,@RequestParam EventLevel level,@RequestParam Long institutionId,
            @RequestParam(required=false) Long departmentId,@RequestParam ParticipationType participationType,@RequestParam int minTeamSize,
            @RequestParam int maxTeamSize,@RequestParam int capacity,@RequestParam LocalDateTime registrationClose,@RequestParam LocalDate eventDate,
            @RequestParam LocalTime startTime,@RequestParam LocalTime endTime,@RequestParam String venue,@RequestParam String city,
            @RequestParam String state,@RequestParam String country,@RequestParam boolean online,@RequestParam(required=false) String meetingLink,
            @RequestParam double registrationFee,@RequestParam String rules,@RequestParam(required=false) String action,
            @RequestParam(required=false) MultipartFile poster,@RequestParam(required=false) MultipartFile brochure) throws IOException {
        EventCategory category = categoryId == null ? null : categories.findById(categoryId).orElse(null);
        if (category == null) {
            prepareEventForm(model);
            model.addAttribute("error", "Select a valid event category.");
            return "event-form";
        }
        Event e=new Event();e.setName(name);e.setShortDescription(shortDescription);e.setFullDescription(fullDescription);
        User organizer=user(d);
        OrganizerProfile profile=organizerProfiles.findByUser(organizer)
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Organizer profile is not assigned"));
        if(!profile.isApproved()) throw new org.springframework.security.access.AccessDeniedException("Organizer account is not approved");
        Institution ownedInstitution=profile.getInstitution();
        if(ownedInstitution==null) throw new org.springframework.security.access.AccessDeniedException("Organizer institution is not assigned");
        e.setCategory(category);e.setLevel(level);e.setOrganizingInstitution(ownedInstitution);
        if(departmentId!=null){
            Department department=departments.findById(departmentId).orElseThrow();
            if(!ownedInstitution.getId().equals(department.getInstitution().getId()))
                throw new org.springframework.security.access.AccessDeniedException("Department belongs to another institution");
            e.setOrganizingDepartment(department);
        }
        e.setOrganizer(organizer);e.setParticipationType(participationType);e.setMinTeamSize(minTeamSize);e.setMaxTeamSize(maxTeamSize);e.setCapacity(capacity);
        e.setRegistrationOpen(LocalDateTime.now());e.setRegistrationClose(registrationClose);e.setEventDate(eventDate);e.setStartTime(startTime);e.setEndTime(endTime);
        e.setVenue(venue);e.setCity(city);e.setState(state);e.setCountry(country);e.setOnline(online);e.setMeetingLink(meetingLink);
        e.setRegistrationFee(registrationFee);e.setRules(rules);e.setStatus("submit".equals(action)?EventStatus.PENDING_APPROVAL:EventStatus.DRAFT);
        e.setPosterUrl(cloudinaryUploads.uploadPoster(poster));
        e.setBrochureUrl(cloudinaryUploads.uploadBrochure(brochure));
        Event savedEvent = events.save(e);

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
    private void prepareEventForm(Model model){
        model.addAttribute("institutions",institutions.findAll());model.addAttribute("departments",departments.findAll());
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
        m.addAttribute("event",e);m.addAttribute("registrations",registrations.findByEvent(e));return "attendance";
    }
    @PostMapping("/registrations/{id}/approve")
    public String approveRegistration(@AuthenticationPrincipal UserDetails d,@PathVariable Long id){
        Registration r=registrations.findById(id).orElseThrow();
        ownership.requireEventOwner(user(d),r.getEvent());
        r.setStatus(RegistrationStatus.APPROVED);registrations.save(r);
        return "redirect:/organizer/events/"+r.getEvent().getId()+"/registrations";
    }
    @PostMapping("/attendance")
    public String attendance(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam Long studentId,@RequestParam boolean present){
        Event e=events.findById(eventId).orElseThrow();ownership.requireEventOwner(user(d),e);
        User s=users.findById(studentId).orElseThrow();
        Attendance a=attendance.findByEventAndStudent(e,s).orElse(new Attendance());a.setEvent(e);a.setStudent(s);a.setPresent(present);attendance.save(a);
        if(present) { try{xp.award(s,50,"Verified event attendance","attendance-"+e.getId()+"-"+s.getId());}catch(Exception ignored){}}
        return "redirect:/organizer/events/"+eventId+"/registrations";
    }
    @PostMapping("/winners")
    public String winner(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam Long studentId,@RequestParam String place){
        Event event=events.findById(eventId).orElseThrow();ownership.requireEventOwner(user(d),event);
        Winner w=new Winner();w.setEvent(event);w.setStudent(users.findById(studentId).orElseThrow());w.setPlace(place);winners.save(w);return "redirect:/organizer";
    }
    @PostMapping("/missions")
    public String mission(@AuthenticationPrincipal UserDetails d,@RequestParam String title,@RequestParam String description,@RequestParam int xpReward,@RequestParam LocalDateTime deadline){
        Mission m=new Mission();m.setTitle(title);m.setDescription(description);m.setXpReward(xpReward);m.setDeadline(deadline.atZone(java.time.ZoneId.systemDefault()).toInstant());m.setOrganizer(user(d));m.setPublished(true);missions.save(m);return "redirect:/organizer";
    }
    @PostMapping("/missions/{id}/completions/{completionId}/approve")
    public String approveMission(@AuthenticationPrincipal UserDetails d,@PathVariable Long id,@PathVariable Long completionId){
        MissionCompletion c=completions.findById(completionId).orElseThrow();
        if (!c.getMission().getOrganizer().getId().equals(user(d).getId()))
            throw new org.springframework.security.access.AccessDeniedException("Mission belongs to another organizer");
        if (!c.getMission().getId().equals(id)) throw new IllegalArgumentException("Completion does not belong to the mission");
        c.setStatus(CompletionStatus.APPROVED);completions.save(c);
        xp.award(c.getStudent(),c.getMission().getXpReward(),"Mission completed: "+c.getMission().getTitle(),"mission-"+c.getMission().getId()+"-"+c.getStudent().getId());
        return "redirect:/organizer";
    }
    @PostMapping("/heroes/{id}/approve")
    public String approveHero(@PathVariable Long id){HeroNomination h=heroes.findById(id).orElseThrow();h.setStatus(NominationStatus.APPROVED);heroes.save(h);xp.award(h.getNominee(),100,"Hidden Hero recognition","hero-"+h.getId());return "redirect:/organizer";}
    @PostMapping("/certificates")
    public String certificate(@AuthenticationPrincipal UserDetails d,@RequestParam Long eventId,@RequestParam Long studentId,@RequestParam String type){
        Event event=events.findById(eventId).orElseThrow();ownership.requireEventOwner(user(d),event);
        Certificate c=new Certificate();c.setEvent(event);c.setStudent(users.findById(studentId).orElseThrow());c.setType(type);c.setReference("CERT-"+UUID.randomUUID().toString().substring(0,10).toUpperCase());certificates.save(c);return "redirect:/organizer";
    }
}
