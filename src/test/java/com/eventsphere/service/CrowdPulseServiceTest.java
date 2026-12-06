package com.eventsphere.service;

import com.eventsphere.entity.*;
import com.eventsphere.repository.AttendanceRepository;
import com.eventsphere.repository.RegistrationRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CrowdPulseServiceTest {
    @Test
    void distinguishesConfirmedWaitlistedAndVerifiedAttendance() {
        RegistrationRepository registrations=mock(RegistrationRepository.class);
        AttendanceRepository attendance=mock(AttendanceRepository.class);
        CrowdPulseService service=new CrowdPulseService(registrations,attendance);
        Event event=new Event();
        event.setCapacity(4);
        User student=new User();
        Institution institution=new Institution();
        institution.setName("Engineering College");
        student.setInstitution(institution);

        Registration confirmed=registration(event,student,RegistrationStatus.CONFIRMED);
        Registration approved=registration(event,student,RegistrationStatus.APPROVED);
        Registration waitlisted=registration(event,student,RegistrationStatus.WAITLISTED);
        Registration cancelled=registration(event,student,RegistrationStatus.CANCELLED);
        Attendance checkIn=new Attendance();
        checkIn.setEvent(event);
        checkIn.setStudent(student);
        checkIn.setPresent(true);
        when(registrations.findByEvent(event)).thenReturn(List.of(confirmed,approved,waitlisted,cancelled));
        when(attendance.findByEvent(event)).thenReturn(List.of(checkIn));

        CrowdPulseService.Snapshot snapshot=service.forEvent(event);

        assertEquals(4,snapshot.totalRegistrations());
        assertEquals(2,snapshot.confirmedRegistrations());
        assertEquals(1,snapshot.waitlistedRegistrations());
        assertEquals(1,snapshot.actualAttendance());
        assertEquals(2,snapshot.projectedAttendance());
        assertEquals(50.0,snapshot.capacityUtilizationPercent());
        assertEquals(3,snapshot.institutionParticipation().get("Engineering College"));
        assertEquals(14,snapshot.registrationDates().size());
        assertEquals(14,snapshot.dailyRegistrationCounts().size());
    }

    private Registration registration(Event event,User student,RegistrationStatus status) {
        Registration registration=new Registration();
        registration.setEvent(event);
        registration.setStudent(student);
        registration.setStatus(status);
        registration.setCreatedAt(Instant.now());
        return registration;
    }
}
