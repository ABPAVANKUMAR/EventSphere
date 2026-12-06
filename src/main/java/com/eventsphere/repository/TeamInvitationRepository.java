package com.eventsphere.repository;

import com.eventsphere.entity.Team;
import com.eventsphere.entity.TeamInvitation;
import com.eventsphere.entity.TeamInvitationStatus;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamInvitationRepository extends JpaRepository<TeamInvitation, Long> {
    Optional<TeamInvitation> findByTeamAndInvitee(Team team, User invitee);
    List<TeamInvitation> findByInviteeAndStatusOrderByCreatedAtDesc(User invitee, TeamInvitationStatus status);
    List<TeamInvitation> findByTeamOrderByCreatedAtDesc(Team team);
    long countByTeamAndStatus(Team team, TeamInvitationStatus status);
}
