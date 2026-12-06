package com.eventsphere.service;

import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegistrationServiceTest {
    @Test
    void waitlistsRegistrationWhenCapacityIsFull() {
        RegistrationRepository registrations=mock(RegistrationRepository.class);
        StudentProfileRepository profiles=mock(StudentProfileRepository.class);
        NotificationRepository notifications=mock(NotificationRepository.class);
        EventRepository events=mock(EventRepository.class);
        EventEligibilityService eligibility=new EventEligibilityService();
        RegistrationService service=new RegistrationService(registrations,profiles,notifications,eligibility,events);
        Institution institution=new Institution(); institution.setId(1L); institution.setVerified(true); institution.setCountry("India");
        Department department=new Department(); department.setId(2L); department.setInstitution(institution);
        StudentProfile profile=new StudentProfile(); profile.setInstitution(institution); profile.setDepartment(department); profile.setAcademicYear(2);
        User student=new User(); student.setId(3L); student.getRoles().add(new Role("STUDENT"));
        Event event=new Event(); event.setStatus(EventStatus.APPROVED); event.setCapacity(1); event.setLevel(EventLevel.INTER_COLLEGE);
        event.setOrganizingInstitution(institution);
        when(registrations.findByEventAndStudent(event,student)).thenReturn(Optional.empty());
        when(registrations.countByEventAndStatusIn(event,
                java.util.List.of(RegistrationStatus.PENDING,RegistrationStatus.APPROVED,RegistrationStatus.CONFIRMED)))
                .thenReturn(1L);
        when(profiles.findByUser(student)).thenReturn(Optional.of(profile));
        when(registrations.save(any(Registration.class))).thenAnswer(invocation -> {
            Registration saved=invocation.getArgument(0); return saved;
        });
        Registration saved=service.register(event,student);
        assertEquals(RegistrationStatus.WAITLISTED,saved.getStatus());
    }

    @Test
    void cancelledRegistrationsDoNotConsumeCapacity() {
        RegistrationRepository registrations=mock(RegistrationRepository.class);
        StudentProfileRepository profiles=mock(StudentProfileRepository.class);
        NotificationRepository notifications=mock(NotificationRepository.class);
        EventRepository events=mock(EventRepository.class);
        RegistrationService service=new RegistrationService(registrations,profiles,notifications,
                new EventEligibilityService(),events);
        Institution institution=new Institution(); institution.setId(1L); institution.setCountry("India");
        Department department=new Department(); department.setId(2L); department.setInstitution(institution);
        StudentProfile profile=new StudentProfile(); profile.setInstitution(institution); profile.setDepartment(department);
        User student=new User(); student.setId(3L); student.getRoles().add(new Role("STUDENT"));
        Event event=new Event(); event.setId(4L); event.setStatus(EventStatus.APPROVED);
        event.setCapacity(1); event.setLevel(EventLevel.INTER_COLLEGE); event.setOrganizingInstitution(institution);
        when(events.findByIdForUpdate(4L)).thenReturn(Optional.of(event));
        when(registrations.findByEventAndStudent(event,student)).thenReturn(Optional.empty());
        when(registrations.countByEventAndStatusIn(event,
                java.util.List.of(RegistrationStatus.PENDING,RegistrationStatus.APPROVED,RegistrationStatus.CONFIRMED)))
                .thenReturn(0L);
        when(profiles.findByUser(student)).thenReturn(Optional.of(profile));
        when(registrations.save(any(Registration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Registration saved=service.register(event,student);

        assertEquals(RegistrationStatus.CONFIRMED,saved.getStatus());
    }

    @Test
    void cancellingAConfirmedRegistrationPromotesTheOldestWaitlistedStudent() {
        RegistrationRepository registrations=mock(RegistrationRepository.class);
        StudentProfileRepository profiles=mock(StudentProfileRepository.class);
        NotificationRepository notifications=mock(NotificationRepository.class);
        EventRepository events=mock(EventRepository.class);
        RegistrationService service=new RegistrationService(registrations,profiles,notifications,
                new EventEligibilityService(),events);
        Event event=new Event(); event.setId(5L); event.setCapacity(1);
        User confirmedStudent=new User(); confirmedStudent.setId(1L);
        Registration confirmed=new Registration(); confirmed.setEvent(event);
        confirmed.setStudent(confirmedStudent); confirmed.setStatus(RegistrationStatus.CONFIRMED);
        User waitingStudent=new User(); waitingStudent.setId(2L);
        Registration waitlisted=new Registration(); waitlisted.setEvent(event);
        waitlisted.setStudent(waitingStudent); waitlisted.setStatus(RegistrationStatus.WAITLISTED);
        when(events.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        when(registrations.countByEventAndStatusIn(event,
                java.util.List.of(RegistrationStatus.PENDING,RegistrationStatus.APPROVED,RegistrationStatus.CONFIRMED)))
                .thenReturn(0L);
        when(registrations.findByEventAndStatusOrderByCreatedAtAsc(event,RegistrationStatus.WAITLISTED))
                .thenReturn(java.util.List.of(waitlisted));
        when(registrations.save(any(Registration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.cancel(confirmed);

        assertEquals(RegistrationStatus.CANCELLED,confirmed.getStatus());
        assertEquals(RegistrationStatus.CONFIRMED,waitlisted.getStatus());
        verify(notifications).save(any(com.eventsphere.entity.Notification.class));
    }
    @Test
    void preventsDuplicateRegistration() {
        RegistrationRepository registrations=mock(RegistrationRepository.class);
        StudentProfileRepository profiles=mock(StudentProfileRepository.class);
        NotificationRepository notifications=mock(NotificationRepository.class);
        RegistrationService service=new RegistrationService(registrations, profiles, notifications);
        var event=new Event(); var student=new User();
        student.getRoles().add(new Role("STUDENT"));
        var existing=new Registration();
        when(registrations.findByEventAndStudent(event,student)).thenReturn(Optional.of(existing));
        assertThrows(IllegalArgumentException.class, () -> service.register(event,student));
    }

    @Test
    void rejectsRegistrationAfterDeadline() {
        RegistrationRepository registrations=mock(RegistrationRepository.class);
        StudentProfileRepository profiles=mock(StudentProfileRepository.class);
        NotificationRepository notifications=mock(NotificationRepository.class);
        RegistrationService service=new RegistrationService(registrations, profiles, notifications);
        var event=new Event(); event.setStatus(EventStatus.APPROVED); event.setRegistrationClose(LocalDateTime.now().minusDays(1));
        var student=new User();
        student.getRoles().add(new Role("STUDENT"));
        when(registrations.findByEventAndStudent(event,student)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.register(event,student));
    }
}
