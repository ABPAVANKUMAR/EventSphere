package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(uniqueConstraints=@UniqueConstraint(name="uk_mission_completion", columnNames={"mission_id","student_id"}))
@Getter @Setter @NoArgsConstructor
public class MissionCompletion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private Mission mission;
    @ManyToOne(optional=false) private User student;
    @Column(length=5000) private String evidence;
    @Column(length=2000) private String reviewComment;
    @Enumerated(EnumType.STRING) private CompletionStatus status = CompletionStatus.PENDING;
    private Instant submittedAt = Instant.now();
}
