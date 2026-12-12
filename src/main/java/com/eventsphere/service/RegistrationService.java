package com.eventsphere.service;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;

@Service
public class RegistrationService {
    private static final List<RegistrationStatus> CAPACITY_OCCUPYING_STATUSES =
            List.of(RegistrationStatus.PENDING,RegistrationStatus.APPROVED,RegistrationStatus.CONFIRMED);
    private final RegistrationRepository registrations;
    private final StudentProfileRepository profiles;
    private final NotificationRepository notifications;
    private final EventEligibilityService eligibility;
    private final EventRepository eventRepository;
    public RegistrationService(RegistrationRepository registrations, StudentProfileRepository profiles, NotificationRepository notifications) {
        this(registrations, profiles, notifications, null, null);
    }
    @Autowired
    public RegistrationService(RegistrationRepository registrations, StudentProfileRepository profiles,
                               NotificationRepository notifications, EventEligibilityService eligibility,
                               EventRepository eventRepository) {
        this.registrations = registrations; this.profiles = profiles; this.notifications = notifications;
        this.eligibility = eligibility; this.eventRepository=eventRepository;
    }
    @Transactional
    public Registration register(Event event, User student) {
        if(eventRepository != null && event.getId()!=null)
            event=eventRepository.findByIdForUpdate(event.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        boolean studentRole=student.getRoles().stream().anyMatch(role -> "STUDENT".equals(role.getName()));
        if(!studentRole) throw new IllegalArgumentException("Only student accounts can register for events");
        if (registrations.findByEventAndStudent(event, student).isPresent()) throw new IllegalArgumentException("Already registered");
        if (!event.getStatus().isRegisterable()) throw new IllegalArgumentException("Event is not open for registration");
        LocalDateTime now = LocalDateTime.now();
        if (event.getRegistrationOpen() != null && now.isBefore(event.getRegistrationOpen())) throw new IllegalArgumentException("Registration has not opened");
        if (event.getRegistrationClose() != null && now.isAfter(event.getRegistrationClose())) throw new IllegalArgumentException("Registration deadline passed");
        StudentProfile profile = profiles.findByUser(student)
                .orElseThrow(() -> new IllegalArgumentException("Student profile is required"));
        if (eligibility != null) eligibility.requireEligible(event, profile);
        Registration registration = new Registration();
        registration.setEvent(event); registration.setStudent(student);
        registration.setReference("EVT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
        long activeCount=registrations.countByEventAndStatusIn(event,CAPACITY_OCCUPYING_STATUSES);
        RegistrationStatus status=event.getCapacity()>0 && activeCount>=event.getCapacity()
                ? RegistrationStatus.WAITLISTED : RegistrationStatus.CONFIRMED;
        registration.setStatus(status);
        Registration saved = registrations.save(registration);
        Notification notification = new Notification();
        notification.setRecipient(student);
        notification.setMessage(status==RegistrationStatus.CONFIRMED
                ? "Registration confirmed for " + event.getName() + ". Reference: " + saved.getReference()
                : "Registration waitlisted for " + event.getName() + ". Reference: " + saved.getReference());
        notifications.save(notification);
        return saved;
    }

    @Transactional
    public void cancel(Registration registration) {
        if(registration.getStatus()==RegistrationStatus.CANCELLED)
            throw new IllegalArgumentException("Registration is already cancelled");
        Event event=registration.getEvent();
        if(eventRepository != null && event.getId()!=null)
            event=eventRepository.findByIdForUpdate(event.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        final Event lockedEvent=event;
        registration.setEvent(lockedEvent);
        registration.setStatus(RegistrationStatus.CANCELLED);
        registrations.save(registration);
        if(lockedEvent.getCapacity()>0) {
            long active=registrations.countByEventAndStatusIn(lockedEvent,CAPACITY_OCCUPYING_STATUSES);
            if(active<lockedEvent.getCapacity()) {
                registrations.findByEventAndStatusOrderByCreatedAtAsc(lockedEvent,RegistrationStatus.WAITLISTED).stream().findFirst()
                        .ifPresent(waitlisted -> {
                            waitlisted.setStatus(RegistrationStatus.CONFIRMED);
                            registrations.save(waitlisted);
                            Notification notification=new Notification();
                            notification.setRecipient(waitlisted.getStudent());
                            notification.setMessage("You moved from waitlist to confirmed for " + lockedEvent.getName()
                                    + ". Reference: " + waitlisted.getReference());
                            notifications.save(notification);
                        });
            }
        }
    }
}
