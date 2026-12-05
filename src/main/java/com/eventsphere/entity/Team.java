package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
public class Team {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String name;
    @ManyToOne(optional=false) private Event event;
    @ManyToOne(optional=false) private User leader;
}
