package com.eventsphere.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "team_invitations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_team_invitation_team_invitee",
                columnNames = {"team_id", "invitee_id"}),
        indexes = @Index(name = "idx_team_invitation_invitee_status", columnList = "invitee_id,status"))
@Getter
@Setter
@NoArgsConstructor
public class TeamInvitation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Team team;

    @ManyToOne(optional = false)
    private User inviter;

    @ManyToOne(optional = false)
    private User invitee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TeamInvitationStatus status = TeamInvitationStatus.PENDING;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant respondedAt;
}
