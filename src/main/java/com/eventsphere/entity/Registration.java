package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(uniqueConstraints=@UniqueConstraint(name="uk_registration", columnNames={"event_id","student_id"}),
       indexes=@Index(name="idx_registration_status", columnList="status"))
@Getter @Setter @NoArgsConstructor
public class Registration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private Event event;
    @ManyToOne(optional=false) private User student;
    @ManyToOne private Team team;
    @Column(unique=true, nullable=false) private String reference;
    @Enumerated(EnumType.STRING) private RegistrationStatus status = RegistrationStatus.PENDING;
    private Instant createdAt = Instant.now();
}
