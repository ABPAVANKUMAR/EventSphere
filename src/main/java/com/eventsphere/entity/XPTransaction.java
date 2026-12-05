package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(uniqueConstraints=@UniqueConstraint(name="uk_xp_reward", columnNames={"student_id","rewardKey"}))
@Getter @Setter @NoArgsConstructor
public class XPTransaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private User student;
    private int xp;
    @Column(length=1000) private String reason;
    private String rewardKey;
    private Instant createdAt = Instant.now();
}
