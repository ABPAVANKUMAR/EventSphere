package com.eventsphere.repository;
import com.eventsphere.entity.OrganizerProfile;
import com.eventsphere.entity.User;
import com.eventsphere.entity.Institution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
public interface OrganizerProfileRepository extends JpaRepository<OrganizerProfile,Long> {
    Optional<OrganizerProfile> findByUser(User user);
    List<OrganizerProfile> findByInstitution(Institution institution);
}
