package com.eventsphere.config;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.*;

@Component
@Profile("default")
public class DataInitializer implements CommandLineRunner {
    private final RoleRepository roles; private final UserRepository users; private final PasswordEncoder encoder;
    private final UniversityRepository universities; private final InstitutionRepository institutions;
    private final DepartmentRepository departments; private final StudentProfileRepository profiles;
    private final OrganizerProfileRepository organizers; private final EventCategoryRepository categories;
    private final EventRepository events; private final RegistrationRepository registrations;
    private final MissionRepository missions; private final XPTransactionRepository xp;
    private final InstitutionAdminProfileRepository institutionAdmins;

    public DataInitializer(RoleRepository roles, UserRepository users, PasswordEncoder encoder,
            UniversityRepository universities, InstitutionRepository institutions, DepartmentRepository departments,
            StudentProfileRepository profiles, OrganizerProfileRepository organizers, EventCategoryRepository categories,
            EventRepository events, RegistrationRepository registrations, MissionRepository missions,
            XPTransactionRepository xp, InstitutionAdminProfileRepository institutionAdmins) {
        this.roles=roles; this.users=users; this.encoder=encoder; this.universities=universities;
        this.institutions=institutions; this.departments=departments; this.profiles=profiles;
        this.organizers=organizers; this.categories=categories; this.events=events;
        this.registrations=registrations; this.missions=missions; this.xp=xp;
        this.institutionAdmins=institutionAdmins;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;
        for (String name : List.of("ADMIN","INSTITUTION_ADMIN","ORGANIZER","STUDENT"))
            if (roles.findByName(name).isEmpty()) roles.save(new Role(name));
        Role adminRole=roles.findByName("ADMIN").orElseThrow();
        Role institutionAdminRole=roles.findByName("INSTITUTION_ADMIN").orElseThrow();
        Role organizerRole=roles.findByName("ORGANIZER").orElseThrow();
        Role studentRole=roles.findByName("STUDENT").orElseThrow();
        User admin=createUser("admin@eventsphere.edu","Admin User","password",adminRole);

        University vt=univ("Visvesvaraya Technological University","VTU","Belagavi","https://vtu.ac.in");
        University du=univ("Deccan University","DECCAN","Pune","https://deccan.example");
        Institution tech=institution("National Engineering College","NEC","Engineering College",vt,"Karnataka","Bengaluru");
        Institution arts=institution("River Valley Arts & Science","RVASC","Arts and Science College",du,"Maharashtra","Pune");
        Institution poly=institution("Central Polytechnic Institute","CPI","Polytechnic",vt,"Karnataka","Mysuru");
Institution bgs=new Institution(); bgs.setName("BGS College of Engineering and Technology"); bgs.setCode("BGCET"); bgs.setInstitutionType("Engineering College"); bgs.setState("Karnataka"); bgs.setCity("Bengaluru"); bgs.setEmail("connect@bgcet.example.edu"); bgs.setVerified(false); institutions.save(bgs);

        User institutionAdmin=createUser("institution.admin@nec.example","NEC Institution Admin","password",institutionAdminRole);
        institutionAdmin.setInstitution(tech); institutionAdmin=users.save(institutionAdmin);
        InstitutionAdminProfile institutionAdminProfile=new InstitutionAdminProfile();
        institutionAdminProfile.setUser(institutionAdmin); institutionAdminProfile.setInstitution(tech); institutionAdminProfile.setApproved(true);
        institutionAdmins.save(institutionAdminProfile);

        Department cse=department("Computer Science and Engineering","CSE",tech);
        Department aiml=department("Artificial Intelligence and Machine Learning","AIML",tech);
        Department ise=department("Information Science and Engineering","ISE",tech);
        Department ece=department("Electronics and Communication Engineering","ECE",tech);
        Department eee=department("Electrical and Electronics Engineering","EEE",tech);
        Department mech=department("Mechanical Engineering","ME",tech);
        Department sci=department("Applied Sciences","AS",arts);
        Department civil=department("Civil Engineering","CE",poly);

        List<User> organizers=new ArrayList<>();
        for (int i=1;i<=2;i++) {
            User u=createUser("organizer"+i+"@eventsphere.edu","Event Organizer "+i,"password",organizerRole);
            Institution organizerInstitution=i==1?tech:arts;
            u.setInstitution(organizerInstitution); u=users.save(u);
            OrganizerProfile op=new OrganizerProfile(); op.setUser(u); op.setInstitution(organizerInstitution); op.setStatus(com.eventsphere.entity.ApplicationStatus.APPROVED);
            this.organizers.save(op); organizers.add(u);
        }
        List<User> students=new ArrayList<>();
        for (int i=1;i<=15;i++) {
            User u=createUser("student"+i+"@eventsphere.edu","Student "+i,"password",studentRole);
            StudentProfile sp=new StudentProfile(); sp.setUser(u);
            Institution studentInstitution=i<=10?tech:(i<=13?arts:poly);
            u.setInstitution(studentInstitution); u=users.save(u);
            sp.setInstitution(studentInstitution);
            sp.setDepartment(i<=10?(i%2==0?cse:aiml):(i<=13?sci:civil));
            sp.setAcademicYear((i%4)+1); sp.setInterests("coding, technology, innovation");
            sp.setTechnicalSkills(i%3==0?"Python, AI":"Java, Web");
            sp.setNonTechnicalSkills("Leadership, Communication"); sp.setPreferredCategories("Hackathon,Technical");
            sp.setPreferredParticipationType(i%2==0?"TEAM":"INDIVIDUAL"); sp.setXp(i*25);
            profiles.save(sp); students.add(u);
        }
        for (String c : List.of("Technical","Non-Technical","Cultural","Sports","Academic","Innovation","Entrepreneurship","Hackathon","Workshop","Seminar","Conference","Social Service","Other")) {
            if (categories.findByName(c).isEmpty()) categories.save(new EventCategory(null,c));
        }
        EventLevel[] levels=EventLevel.values();
        String[] names={"Code Nexus","AIML Symposium","College Innovathon","Inter College Ideathon","VTU Sports Meet",
                "State Science Expo","National Hack Championship","Global Tech Summit","CSE Project Expo","Campus Cultural Night",
                "Women in Tech Forum","Robotics Challenge"};
        for (int i=0;i<names.length;i++) {
            Event e=new Event(); e.setName(names[i]); e.setShortDescription("A professionally managed "+names[i]+" event.");
            e.setFullDescription("Join "+names[i]+" for learning, collaboration, competition, and achievement.");
            e.setCategory(categories.findByName(i%3==0?"Hackathon":(i%3==1?"Technical":"Cultural")).orElseThrow());
            e.setLevel(levels[i%levels.length]); e.setOrganizingInstitution(i%4==1?arts:tech);
            e.setOrganizingDepartment(i<2?(i==0?cse:aiml):(i<4?cse:null));
            e.setOrganizer(organizers.get(i%organizers.size())); e.setAcademicYear((i%4)+1);
            e.setParticipationType(i%4==0?ParticipationType.TEAM:ParticipationType.INDIVIDUAL);
            e.setMinTeamSize(i%4==0?2:1); e.setMaxTeamSize(i%4==0?4:1); e.setCapacity(20+i*3);
            e.setRegistrationOpen(LocalDateTime.now().minusDays(2)); e.setRegistrationClose(LocalDateTime.now().plusDays(30+i));
            e.setEventDate(LocalDate.now().plusDays(35+i)); e.setStartTime(LocalTime.of(9,0)); e.setEndTime(LocalTime.of(17,0));
            e.setVenue(i%2==0?"Main Auditorium":"Innovation Lab"); e.setCity(i%2==0?"Bengaluru":"Pune");
            e.setState(i%2==0?"Karnataka":"Maharashtra"); e.setCountry("India"); e.setOnline(i%5==0);
            e.setMeetingLink(e.isOnline()?"https://meet.eventsphere.example/"+i:null);
            e.setRegistrationFee(i%4==0?500:0); e.setRules("Participants must carry a valid institutional ID.");
            e.setStatus(EventStatus.APPROVED); events.save(e);
            if (i<8) {
                Registration r=new Registration(); r.setEvent(e); r.setStudent(students.get(i));
                r.setReference("EVT-"+String.format("SAMP%04d",i)); r.setStatus(i%3==0?RegistrationStatus.CONFIRMED:RegistrationStatus.PENDING);
                registrations.save(r);
            }
        }
        Mission mission=new Mission(); mission.setTitle("Campus Kindness Mission");
        mission.setDescription("Help three classmates prepare for an event and submit a short reflection.");
        mission.setXpReward(150); mission.setDeadline(Instant.now().plusSeconds(86400*30));
        mission.setOrganizer(organizers.get(0)); mission.setPublished(true); missions.save(mission);
        XPTransaction tx=new XPTransaction(); tx.setStudent(students.get(0)); tx.setXp(50);
        tx.setReason("Verified attendance"); tx.setRewardKey("sample-attendance"); tx.setCreatedAt(Instant.now());
        xp.save(tx);
    }
    private User createUser(String email,String name,String password,Role role) {
        User u=new User(); u.setEmail(email); u.setFullName(name); u.setPassword(encoder.encode(password));
        u.getRoles().add(role); return users.save(u);
    }
    private University univ(String n,String c,String l,String w){ return universities.findByCode(c).map(u->{u.setVerified(true);return universities.save(u);}).orElseGet(()->{University u=new University();u.setName(n);u.setCode(c);u.setLocation(l);u.setWebsite(w);u.setVerified(true);return universities.save(u);}); }
    private Institution institution(String n,String c,String t,University u,String s,String city){ Institution i=new Institution();i.setName(n);i.setCode(c);i.setInstitutionType(t);i.setUniversity(u);i.setState(s);i.setCity(city);i.setEmail(c.toLowerCase()+"@example.edu");i.setVerified(true);return institutions.save(i);}
    private Department department(String n,String c,Institution i){ Department d=new Department();d.setName(n);d.setCode(c);d.setInstitution(i);return departments.save(d);}
}
