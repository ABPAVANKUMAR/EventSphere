package com.eventsphere.service;

import com.eventsphere.entity.Attendance;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.Registration;
import com.eventsphere.entity.RegistrationStatus;
import com.eventsphere.repository.AttendanceRepository;
import com.eventsphere.repository.RegistrationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class CrowdPulseService {
    private static final ZoneId APPLICATION_ZONE = ZoneId.of("Asia/Kolkata");
    private static final int TREND_DAYS = 14;
    private static final DateTimeFormatter DATE_LABEL = DateTimeFormatter.ofPattern("d MMM");

    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;

    public CrowdPulseService(RegistrationRepository registrations, AttendanceRepository attendance) {
        this.registrations = registrations;
        this.attendance = attendance;
    }

    public Snapshot forEvent(Event event) {
        List<Registration> eventRegistrations = registrations.findByEvent(event);
        List<Attendance> eventAttendance = attendance.findByEvent(event);
        long active = eventRegistrations.stream()
                .filter(registration -> registration.getStatus() == RegistrationStatus.CONFIRMED
                        || registration.getStatus() == RegistrationStatus.APPROVED)
                .count();
        long waitlisted = eventRegistrations.stream()
                .filter(registration -> registration.getStatus() == RegistrationStatus.WAITLISTED)
                .count();
        long actualAttendance = eventAttendance.stream().filter(Attendance::isPresent).count();
        double capacityUtilization = event.getCapacity() <= 0
                ? 0 : active * 100.0 / event.getCapacity();

        LocalDate today = LocalDate.now(APPLICATION_ZONE);
        LocalDate firstDay = today.minusDays(TREND_DAYS - 1L);
        Map<LocalDate, Long> registrationsPerDay = new TreeMap<>();
        for (int day = 0; day < TREND_DAYS; day++)
            registrationsPerDay.put(firstDay.plusDays(day), 0L);
        for (Registration registration : eventRegistrations) {
            Instant createdAt = registration.getCreatedAt();
            if (createdAt == null) continue;
            LocalDate createdDate = createdAt.atZone(APPLICATION_ZONE).toLocalDate();
            if (registrationsPerDay.containsKey(createdDate))
                registrationsPerDay.compute(createdDate, (date, count) -> count + 1);
        }

        List<String> dates = new ArrayList<>(TREND_DAYS);
        List<Long> dailyCounts = new ArrayList<>(TREND_DAYS);
        registrationsPerDay.forEach((date, count) -> {
            dates.add(DATE_LABEL.format(date));
            dailyCounts.add(count);
        });

        Map<String, Long> institutionParticipation = new TreeMap<>();
        eventRegistrations.stream()
                .filter(registration -> registration.getStatus() != RegistrationStatus.CANCELLED)
                .forEach(registration -> {
                    String institution = registration.getStudent().getInstitution() == null
                            ? "Institution not specified"
                            : registration.getStudent().getInstitution().getName();
                    institutionParticipation.merge(institution, 1L, Long::sum);
                });
        Map<String, Long> orderedInstitutionParticipation = new LinkedHashMap<>();
        institutionParticipation.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(entry -> orderedInstitutionParticipation.put(entry.getKey(), entry.getValue()));

        return new Snapshot(eventRegistrations.size(), active, waitlisted, actualAttendance,
                active, event.getCapacity(), capacityUtilization, dates, dailyCounts,
                orderedInstitutionParticipation);
    }

    public record Snapshot(
            long totalRegistrations,
            long confirmedRegistrations,
            long waitlistedRegistrations,
            long actualAttendance,
            long projectedAttendance,
            int capacity,
            double capacityUtilizationPercent,
            List<String> registrationDates,
            List<Long> dailyRegistrationCounts,
            Map<String, Long> institutionParticipation) {}
}
