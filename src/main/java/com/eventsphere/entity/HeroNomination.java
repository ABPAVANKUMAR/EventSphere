package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Getter @Setter @NoArgsConstructor
public class HeroNomination {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private User nominee;
    @ManyToOne(optional=false) private User nominator;
    @Column(length=3000) private String reason;
    @Enumerated(EnumType.STRING) private NominationStatus status = NominationStatus.PENDING;
    @Column(length=2000) private String reviewComment;
    private Instant createdAt = Instant.now();
}
