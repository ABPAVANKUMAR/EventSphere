package com.eventsphere.repository;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.User;
import com.eventsphere.entity.Institution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface EventRepository extends JpaRepository<Event,Long> {
    List<Event> findByStatus(EventStatus status);
    List<Event> findByOrganizer(User organizer);
    List<Event> findByOrganizingInstitution(Institution institution);
    List<Event> findByStatusIn(java.util.Collection<EventStatus> statuses);
    java.util.Optional<Event> findByPosterUrl(String posterUrl);
    java.util.Optional<Event> findByBrochureUrl(String brochureUrl);
    java.util.Optional<Event> findBySubmissionToken(String submissionToken);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);
}
