package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
public class StudentProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(optional=false) @JoinColumn(unique=true) private User user;
    @ManyToOne(optional=false) private Institution institution;
    @ManyToOne(optional=false) private Department department;
    private Integer academicYear;
    @Column(length=2000) private String interests;
    @Column(length=2000) private String technicalSkills;
    @Column(length=2000) private String nonTechnicalSkills;
    private String preferredCategories;
    private String preferredParticipationType;
    private String course;
    private String phone;
    private boolean publicProfile;
    private int xp;
}
