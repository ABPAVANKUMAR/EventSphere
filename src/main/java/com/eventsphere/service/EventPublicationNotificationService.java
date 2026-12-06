package com.eventsphere.service;

import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.Notification;
import com.eventsphere.entity.StudentProfile;
import com.eventsphere.entity.User;
import com.eventsphere.repository.NotificationRepository;
import com.eventsphere.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventPublicationNotificationService {
    private final StudentProfileRepository students;
    private final NotificationRepository notifications;
    private final EventEligibilityService eligibility;

    public EventPublicationNotificationService(StudentProfileRepository students,
                                               NotificationRepository notifications,
                                               EventEligibilityService eligibility) {
        this.students = students;
        this.notifications = notifications;
        this.eligibility = eligibility;
    }

    @Transactional
    public int notifyEligibleStudents(Event event) {
        if (event.getStatus() != EventStatus.APPROVED) {
            throw new IllegalArgumentException("Only published events can notify students.");
        }

        int created = 0;
        for (StudentProfile profile : students.findActiveByRoleName("STUDENT")) {
            User recipient = profile.getUser();
            if (!eligibility.isEligible(event, profile)) {
                continue;
            }

            String dedupeKey = "event-published:" + event.getId() + ":" + recipient.getId();
            if (notifications.existsByDedupeKey(dedupeKey)) {
                continue;
            }

            Notification notification = new Notification();
            notification.setRecipient(recipient);
            notification.setEvent(event);
            notification.setDedupeKey(dedupeKey);
            notification.setMessage(event.getName() + " is published. Date: " + event.getEventDate()
                    + "; venue: " + event.getVenue()
                    + "; registration deadline: " + event.getRegistrationClose()
                    + ". View details: /events/" + event.getId());
            notifications.save(notification);
            created++;
        }
        return created;
    }
}
