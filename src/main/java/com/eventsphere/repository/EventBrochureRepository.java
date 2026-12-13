package com.eventsphere.repository;

import com.eventsphere.entity.BrochureStatus;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventBrochure;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EventBrochureRepository extends JpaRepository<EventBrochure, Long> {
    List<EventBrochure> findByEventOrderByVersionNumberDesc(Event event);
    Optional<EventBrochure> findFirstByEventAndStatusOrderByVersionNumberDesc(Event event, BrochureStatus status);
    Optional<EventBrochure> findByStoredFilename(String storedFilename);

    /** Fetch-joins the event and organizer so callers never touch a lazy proxy outside a session. */
    @Query("select b from EventBrochure b join fetch b.event e join fetch e.organizer "
            + "where b.storedFilename = :storedFilename")
    Optional<EventBrochure> findByStoredFilenameWithEvent(@Param("storedFilename") String storedFilename);
    List<EventBrochure> findByEventAndStatusOrderByVersionNumberDesc(Event event, BrochureStatus status);
}
