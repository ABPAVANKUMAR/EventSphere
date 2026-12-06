package com.eventsphere.repository;
import com.eventsphere.entity.Mission;
import org.springframework.data.jpa.repository.JpaRepository;
import com.eventsphere.entity.User;
import java.util.List;
import java.time.Instant;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface MissionRepository extends JpaRepository<Mission,Long> {
    List<Mission> findByOrganizer(User organizer);

    @Query("select m from Mission m where m.published = true and (m.deadline is null or m.deadline > :now)")
    List<Mission> findAvailableAt(@Param("now") Instant now);
}
