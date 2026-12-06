package com.eventsphere.repository;
import com.eventsphere.entity.TeamMember;
import com.eventsphere.entity.Team;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeamMemberRepository extends JpaRepository<TeamMember,Long> {
    boolean existsByTeamAndUser(Team team, User user);
    long countByTeam(Team team);
    List<TeamMember> findByUserAndAcceptedTrue(User user);
}
