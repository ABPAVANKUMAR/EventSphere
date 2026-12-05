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
        when(registrations.countByEvent(event)).thenReturn(1L);
        when(profiles.findByUser(student)).thenReturn(Optional.of(profile));
        when(registrations.save(any(Registration.class))).thenAnswer(invocation -> {
            Registration saved=invocation.getArgument(0); return saved;
        });
        Registration saved=service.register(event,student);
        assertEquals(RegistrationStatus.WAITLISTED,saved.getStatus());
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
