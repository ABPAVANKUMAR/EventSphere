package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(uniqueConstraints=@UniqueConstraint(name="uk_attendance", columnNames={"event_id","student_id"}))
@Getter @Setter @NoArgsConstructor
public class Attendance {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private Event event;
    @ManyToOne(optional=false) private User student;
    private boolean present;
    private Instant markedAt = Instant.now();
}
