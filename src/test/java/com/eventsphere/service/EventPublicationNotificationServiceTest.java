package com.eventsphere.service;

import com.eventsphere.entity.*;
import com.eventsphere.repository.NotificationRepository;
import com.eventsphere.repository.StudentProfileRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class EventPublicationNotificationServiceTest {
    @Test
    void publicationNotifiesOnlyEligibleActiveStudentsAndLinksTheirEvent() {
        Institution eligibleInstitution = institution(1L);
        Institution otherInstitution = institution(2L);
        StudentProfile eligible = student(eligibleInstitution, "student@example.edu", true);
        StudentProfile ineligible = student(otherInstitution, "other@example.edu", true);
        StudentProfile inactive = student(eligibleInstitution, "inactive@example.edu", false);

        Event event = new Event();
        event.setId(42L);
        event.setName("Robotics Challenge");
        event.setStatus(EventStatus.APPROVED);
        event.setLevel(EventLevel.INTER_COLLEGE);
        event.setEventDate(LocalDate.of(2026, 8, 1));
        event.setVenue("Main auditorium");
        event.setRegistrationClose(LocalDateTime.of(2026, 7, 25, 18, 0));
        event.getEligibleInstitutions().add(eligibleInstitution);

        StudentProfileRepository students = mock(StudentProfileRepository.class);
        NotificationRepository notifications = mock(NotificationRepository.class);
        when(students.findActiveByRoleName("STUDENT")).thenReturn(List.of(eligible, ineligible));
        when(notifications.existsByDedupeKey(anyString())).thenReturn(false);

        int created = new EventPublicationNotificationService(
                students, notifications, new EventEligibilityService()).notifyEligibleStudents(event);

        assertEquals(1, created);
        verify(notifications).save(argThat(notification ->
                notification.getRecipient().equals(eligible.getUser())
                        && notification.getEvent().equals(event)
                        && notification.getMessage().contains("Robotics Challenge")
                        && notification.getMessage().contains("/events/42")));
        verify(notifications, never()).save(argThat(notification ->
                notification.getRecipient().equals(ineligible.getUser())
                        || notification.getRecipient().equals(inactive.getUser())));
    }

    @Test
    void publicationDoesNotCreateDuplicateNotifications() {
        Institution eligibleInstitution = institution(1L);
        StudentProfile eligible = student(eligibleInstitution, "student@example.edu", true);
        Event event = new Event();
        event.setId(42L);
        event.setStatus(EventStatus.APPROVED);
        event.setLevel(EventLevel.INTER_COLLEGE);
        event.getEligibleInstitutions().add(eligibleInstitution);

        StudentProfileRepository students = mock(StudentProfileRepository.class);
        NotificationRepository notifications = mock(NotificationRepository.class);
        when(students.findActiveByRoleName("STUDENT")).thenReturn(List.of(eligible));
        when(notifications.existsByDedupeKey("event-published:42:" + eligible.getUser().getId())).thenReturn(true);

        int created = new EventPublicationNotificationService(
                students, notifications, new EventEligibilityService()).notifyEligibleStudents(event);

        assertEquals(0, created);
        verify(notifications, never()).save(any(Notification.class));
    }

    private Institution institution(long id) {
        Institution institution = new Institution();
        institution.setId(id);
        institution.setName("College " + id);
        return institution;
    }

    private StudentProfile student(Institution institution, String email, boolean active) {
        Department department = new Department();
        department.setId(institution.getId());
        department.setInstitution(institution);

        User user = new User();
        user.setId(institution.getId());
        user.setEmail(email);
        user.setActive(active);
        user.getRoles().add(new Role("STUDENT"));

        StudentProfile profile = new StudentProfile();
        profile.setUser(user);
        profile.setInstitution(institution);
        profile.setDepartment(department);
        return profile;
    }
}
