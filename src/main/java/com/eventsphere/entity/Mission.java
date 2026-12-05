package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Getter @Setter @NoArgsConstructor
public class Mission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    @Column(length=5000) private String description;
    private int xpReward;
    private Instant deadline;
    @ManyToOne(optional=false) private User organizer;
    private boolean published;
}
