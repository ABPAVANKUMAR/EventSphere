package com.eventsphere.repository;
import com.eventsphere.entity.MissionCompletion;
import com.eventsphere.entity.Mission;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MissionCompletionRepository extends JpaRepository<MissionCompletion,Long> {
    List<MissionCompletion> findByStudentOrderBySubmittedAtDesc(User student);
    Optional<MissionCompletion> findByMissionAndStudent(Mission mission, User student);
    List<MissionCompletion> findByMissionInOrderBySubmittedAtDesc(List<Mission> missions);
}
