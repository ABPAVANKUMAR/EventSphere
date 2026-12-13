package com.eventsphere.service;

import com.eventsphere.entity.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CrossCollegeEligibilityTest {
    private final EventEligibilityService service = new EventEligibilityService();

    @Test
    void intraCollegeRestrictsExternalUnlessOrganizerOpensIt() {
        Institution organizer = institution(1L, "VTU", "Karnataka");
        Institution participant = institution(2L, "DU", "Maharashtra");
        StudentProfile profile = profile(participant, department(20L, participant, "CSE"));
        Event event = event(EventLevel.INTRA_COLLEGE, organizer, null);
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event, profile));
        assertFalse(event.isExternalCollegeAllowed());

        event.setAllowExternalCollegeParticipants(true);
        assertDoesNotThrow(() -> service.requireEligible(event, profile));
        assertTrue(event.isExternalCollegeAllowed());
    }

    @Test
    void departmentEventOpensWithExternalFlag() {
        Institution organizer = institution(1L, "VTU", "Karnataka");
        Department organizing = department(10L, organizer, "CSE");
        Institution participant = institution(2L, "DU", "Maharashtra");
        StudentProfile profile = profile(participant, department(20L, participant, "ECE"));
        Event event = event(EventLevel.DEPARTMENT, organizer, organizing);
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event, profile));

        event.setAllowExternalCollegeParticipants(true);
        assertDoesNotThrow(() -> service.requireEligible(event, profile));
    }

    @Test
    void universityEventOpensWithFlagButExplicitUniversityListStillApplies() {
        Institution organizer = institution(1L, "VTU", "Karnataka");
        Institution participant = institution(2L, "DU", "Maharashtra");
        StudentProfile profile = profile(participant, department(20L, participant, "CSE"));
        Event event = event(EventLevel.UNIVERSITY, organizer, null);
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event, profile));

        event.setAllowExternalCollegeParticipants(true);
        assertDoesNotThrow(() -> service.requireEligible(event, profile));

        event.getEligibleUniversities().add(organizer.getUniversity());
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event, profile));
    }

    @Test
    void stateEventOpensWithExternalFlag() {
        Institution organizer = institution(1L, "VTU", "Karnataka");
        Institution participant = institution(2L, "DU", "Maharashtra");
        StudentProfile profile = profile(participant, department(20L, participant, "CSE"));
        Event event = event(EventLevel.STATE, organizer, null);
        event.setState("Karnataka");
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event, profile));

        event.setAllowExternalCollegeParticipants(true);
        assertDoesNotThrow(() -> service.requireEligible(event, profile));
    }

    @Test
    void broadScopesReportExternalCollegeAllowed() {
        Institution organizer = institution(1L, "VTU", "Karnataka");
        for (EventLevel level : new EventLevel[]{EventLevel.INTER_COLLEGE, EventLevel.NATIONAL, EventLevel.INTERNATIONAL}) {
            assertTrue(event(level, organizer, null).isExternalCollegeAllowed(), level.name());
        }
        assertFalse(event(EventLevel.INTRA_COLLEGE, organizer, null).isExternalCollegeAllowed());
    }

    private Institution institution(Long id, String universityCode, String state) {
        Institution institution = new Institution();
        institution.setId(id); institution.setName("Institution " + id);
        institution.setVerified(true); institution.setState(state); institution.setCountry("India");
        University university = new University();
        university.setId(id + 100); university.setCode(universityCode); university.setName(universityCode);
        institution.setUniversity(university);
        return institution;
    }

    private Department department(Long id, Institution institution, String code) {
        Department department = new Department();
        department.setId(id); department.setCode(code); department.setInstitution(institution);
        return department;
    }

    private StudentProfile profile(Institution institution, Department department) {
        StudentProfile profile = new StudentProfile();
        profile.setInstitution(institution); profile.setDepartment(department);
        profile.setAcademicYear(2); profile.setCourse("B.E.");
        return profile;
    }

    private Event event(EventLevel level, Institution institution, Department department) {
        Event event = new Event();
        event.setLevel(level); event.setOrganizingInstitution(institution); event.setOrganizingDepartment(department);
        return event;
    }
}
