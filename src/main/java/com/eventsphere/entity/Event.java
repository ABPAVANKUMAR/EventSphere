
package com.eventsphere.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(indexes = @Index(
        name = "idx_event_dates",
        columnList = "eventDate,registrationClose"
))
@Getter
@Setter
@NoArgsConstructor
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String shortDescription;

    @Column(columnDefinition = "TEXT")
    private String fullDescription;

    @ManyToOne(optional = false)
    private EventCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventLevel level;

    @ManyToOne(optional = false)
    private Institution organizingInstitution;

    @ManyToOne
    private Department organizingDepartment;

    @ManyToOne(optional = false)
    private User organizer;

    private Integer academicYear;

    private String course;

    @Enumerated(EnumType.STRING)
    private ParticipationType participationType = ParticipationType.INDIVIDUAL;

    private int minTeamSize = 1;
    private int maxTeamSize = 1;
    private int capacity;

    private LocalDateTime registrationOpen;
    private LocalDateTime registrationClose;

    private LocalDate eventDate;

    private LocalTime startTime;
    private LocalTime endTime;

    private String venue;
    private String city;
    private String state;

    private String country = "India";

    private boolean online;

    private boolean allowExternalCollegeParticipants;

    private String meetingLink;

    private double registrationFee;

    @Column(columnDefinition = "TEXT")
    private String rules;

    private String posterUrl;
    private String brochureUrl;
    private String contactEmail;
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    private EventStatus status = EventStatus.DRAFT;

    private String rejectionReason;

    @ManyToMany
    @JoinTable(
            name = "event_eligible_institutions",
            joinColumns = @JoinColumn(name = "event_id"),
            inverseJoinColumns = @JoinColumn(name = "institution_id")
    )
    private Set<Institution> eligibleInstitutions = new HashSet<>();

    @ManyToMany
    @JoinTable(
            name = "event_eligible_departments",
            joinColumns = @JoinColumn(name = "event_id"),
            inverseJoinColumns = @JoinColumn(name = "department_id")
    )
    private Set<Department> eligibleDepartments = new HashSet<>();

    @ManyToMany
    @JoinTable(
            name = "event_eligible_universities",
            joinColumns = @JoinColumn(name = "event_id"),
            inverseJoinColumns = @JoinColumn(name = "university_id")
    )
    private Set<University> eligibleUniversities = new HashSet<>();

    @ElementCollection
    @CollectionTable(
            name = "event_eligible_courses",
            joinColumns = @JoinColumn(name = "event_id")
    )
    @Column(name = "course")
    private Set<String> eligibleCourses = new HashSet<>();

    @ElementCollection
    @CollectionTable(
            name = "event_eligible_academic_years",
            joinColumns = @JoinColumn(name = "event_id")
    )
    @Column(name = "academic_year")
    private Set<Integer> eligibleAcademicYears = new HashSet<>();

    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    @Version
    private long version;

    public boolean isExternalCollegeAllowed() {
        return allowExternalCollegeParticipants
                || level == EventLevel.INTER_COLLEGE
                || level == EventLevel.NATIONAL
                || level == EventLevel.INTERNATIONAL;
    }
}

