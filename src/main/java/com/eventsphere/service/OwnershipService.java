package com.eventsphere.service;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class OwnershipService {
    private final OrganizerProfileRepository organizers;

    public OwnershipService(OrganizerProfileRepository organizers) {
        this.organizers = organizers;
    }

    public OrganizerProfile requireApprovedOrganizer(User organizer) {
        OrganizerProfile profile = organizers.findByUser(organizer)
                .orElseThrow(() -> new AccessDeniedException("Organizer profile is not assigned"));
        if (!profile.isEffectivelyApproved()) throw new AccessDeniedException("Organizer account is not approved");
        if (profile.getInstitution() == null)
            throw new AccessDeniedException("Organizer institution is not assigned");
        return profile;
    }

    public void requireEventOwner(User organizer, Event event) {
        if (event == null) throw new AccessDeniedException("Event not found");
        if (!event.getOrganizer().getId().equals(organizer.getId())) {
            throw new AccessDeniedException("The event belongs to another organizer");
        }
        OrganizerProfile profile = requireApprovedOrganizer(organizer);
        if (event.getOrganizingInstitution() == null || profile.getInstitution() == null
                || !event.getOrganizingInstitution().getId().equals(profile.getInstitution().getId())) {
            throw new AccessDeniedException("The event belongs to another institution");
        }
    }

    public void requireStudentProfileOwner(User student, StudentProfile profile) {
        if (profile == null || profile.getUser() == null
                || !profile.getUser().getId().equals(student.getId())) {
            throw new AccessDeniedException("The student profile belongs to another user");
        }
    }

    public void requireRegistrationOwner(User student, Registration registration) {
        if (registration == null || registration.getStudent() == null
                || !registration.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("The registration belongs to another student");
        }
    }

    public void requireNotificationOwner(User student, Notification notification) {
        if (notification == null || notification.getRecipient() == null
                || !notification.getRecipient().getId().equals(student.getId())) {
            throw new AccessDeniedException("The notification belongs to another student");
        }
    }
}
