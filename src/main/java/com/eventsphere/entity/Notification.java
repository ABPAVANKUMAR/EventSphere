package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Getter @Setter @NoArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_notification_dedupe_key", columnNames = "dedupe_key"))
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private User recipient;
    @ManyToOne private Event event;
    @Column(nullable=false, length=1000) private String message;
    @Column(name = "dedupe_key", length = 120)
    private String dedupeKey;
    private boolean readFlag;
    private Instant createdAt = Instant.now();
}
