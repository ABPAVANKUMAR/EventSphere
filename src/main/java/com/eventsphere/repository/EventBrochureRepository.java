package com.eventsphere.repository;

import com.eventsphere.entity.BrochureStatus;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventBrochure;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventBrochureRepository extends JpaRepository<EventBrochure, Long> {
    List<EventBrochure> findByEventOrderByVersionNumberDesc(Event event);
    Optional<EventBrochure> findFirstByEventAndStatusOrderByVersionNumberDesc(Event event, BrochureStatus status);
    Optional<EventBrochure> findByStoredFilename(String storedFilename);
    List<EventBrochure> findByEventAndStatusOrderByVersionNumberDesc(Event event, BrochureStatus status);
}
