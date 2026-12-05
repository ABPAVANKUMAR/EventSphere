package com.eventsphere.repository;
import com.eventsphere.entity.Attendance;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface AttendanceRepository extends JpaRepository<Attendance,Long> {
    Optional<Attendance> findByEventAndStudent(Event event, User student);
    long countByEventAndPresent(Event event, boolean present);
}
