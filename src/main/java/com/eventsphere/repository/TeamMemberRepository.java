package com.eventsphere.repository;
import com.eventsphere.entity.TeamMember;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TeamMemberRepository extends JpaRepository<TeamMember,Long> {}
