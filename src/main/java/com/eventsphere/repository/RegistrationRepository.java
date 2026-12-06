package com.eventsphere.repository;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.Registration;
import com.eventsphere.entity.User;
import com.eventsphere.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface RegistrationRepository extends JpaRepository<Registration,Long> {
    Optional<Registration> findByEventAndStudent(Event event, User student);
    List<Registration> findByStudent(User student);
    List<Registration> findByEvent(Event event);
    List<Registration> findByEventIn(List<Event> events);
    long countByEvent(Event event);
    java.util.List<Registration> findByEventAndStatus(Event event, RegistrationStatus status);
    List<Registration> findByEventAndStatusOrderByCreatedAtAsc(Event event, RegistrationStatus status);
    long countByEventAndStatusIn(Event event, java.util.Collection<RegistrationStatus> statuses);
}
