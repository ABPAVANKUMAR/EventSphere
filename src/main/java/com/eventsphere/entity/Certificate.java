package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Getter @Setter @NoArgsConstructor
public class Certificate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique=true, nullable=false) private String reference;
    @ManyToOne(optional=false) private Event event;
    @ManyToOne(optional=false) private User student;
    private String type;
    private String issuedBy;
    private Instant issuedAt = Instant.now();
}
