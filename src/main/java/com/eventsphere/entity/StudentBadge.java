package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(uniqueConstraints=@UniqueConstraint(name="uk_student_badge", columnNames={"student_id","badge_id"}))
@Getter @Setter @NoArgsConstructor
public class StudentBadge {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private User student;
    @ManyToOne(optional=false) private Badge badge;
}
