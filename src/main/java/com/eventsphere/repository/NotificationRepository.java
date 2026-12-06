package com.eventsphere.repository;
import com.eventsphere.entity.Notification;
import com.eventsphere.entity.User;
import com.eventsphere.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.List;
public interface NotificationRepository extends JpaRepository<Notification,Long> {
    @EntityGraph(attributePaths = "event")
    List<Notification> findByRecipientOrderByCreatedAtDesc(User recipient);
    long countByRecipientAndReadFlag(User recipient, boolean readFlag);
    boolean existsByDedupeKey(String dedupeKey);
    List<Notification> findByEvent(Event event);
}
