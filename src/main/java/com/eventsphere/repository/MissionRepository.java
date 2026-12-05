package com.eventsphere.repository;
import com.eventsphere.entity.Mission;
import org.springframework.data.jpa.repository.JpaRepository;
import com.eventsphere.entity.User;
import java.util.List;
public interface MissionRepository extends JpaRepository<Mission,Long> {
    List<Mission> findByOrganizer(User organizer);
}
