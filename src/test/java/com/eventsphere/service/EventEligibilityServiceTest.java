package com.eventsphere.service;

import com.eventsphere.entity.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EventEligibilityServiceTest {
    private final EventEligibilityService service = new EventEligibilityService();

    @Test
    void rejectsWrongDepartment() {
        Institution institution=institution(1L,"VTU","Karnataka");
        Department organizing=department(10L,institution,"CSE");
        Department studentDepartment=department(11L,institution,"ECE");
        StudentProfile profile=profile(institution,studentDepartment);
        Event event=event(EventLevel.DEPARTMENT,institution,organizing);
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));
    }

    @Test
    void allowsVerifiedCrossCollegeInterCollegeParticipant() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"VTU","Karnataka");
        Department participantDepartment=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,participantDepartment);
        Event event=event(EventLevel.INTER_COLLEGE,organizer,null);
        event.getEligibleInstitutions().add(participant);
        assertDoesNotThrow(() -> service.requireEligible(event,profile));
    }

    @Test
    void rejectsStudentOutsideConfiguredState() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"DU","Maharashtra");
        Department department=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,department);
        Event event=event(EventLevel.STATE,organizer,null);
        event.setState("Karnataka");
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));
    }

    @Test
    void rejectsWrongUniversity() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"DU","Maharashtra");
        Department department=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,department);
        Event event=event(EventLevel.UNIVERSITY,organizer,null);
        event.getEligibleUniversities().add(organizer.getUniversity());
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));
    }

    @Test
    void universityEventDefaultsToTheOrganizingInstitutionsUniversity() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"DU","Maharashtra");
        StudentProfile profile=profile(participant,department(20L,participant,"CSE"));
        Event event=event(EventLevel.UNIVERSITY,organizer,null);

        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));

        participant.setUniversity(organizer.getUniversity());
        assertDoesNotThrow(() -> service.requireEligible(event,profile));
    }

    @Test
    void rejectsInterDepartmentCrossInstitutionStudent() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"DU","Maharashtra");
        Department department=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,department);
        Event event=event(EventLevel.INTER_DEPARTMENT,organizer,department(10L,organizer,"CSE"));
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));
    }

    @Test
    void rejectsIntraCollegeCrossInstitutionStudent() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"DU","Maharashtra");
        Department department=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,department);
        Event event=event(EventLevel.INTRA_COLLEGE,organizer,null);
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));
    }

    @Test
    void rejectsNationalForForeignInstitution() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"DU","Maharashtra"); participant.setCountry("United States");
        Department department=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,department);
        Event event=event(EventLevel.NATIONAL,organizer,null);
        assertThrows(IllegalArgumentException.class, () -> service.requireEligible(event,profile));
    }

    @Test
    void allowsInternationalEligibleInstitution() {
        Institution organizer=institution(1L,"VTU","Karnataka");
        Institution participant=institution(2L,"MIT","United States"); participant.setCountry("United States");
        Department department=department(20L,participant,"CSE");
        StudentProfile profile=profile(participant,department);
        Event event=event(EventLevel.INTERNATIONAL,organizer,null);
        event.getEligibleInstitutions().add(participant);
        assertDoesNotThrow(() -> service.requireEligible(event,profile));
    }

    private Institution institution(Long id,String universityCode,String state) {
        Institution institution=new Institution();
        institution.setId(id); institution.setName("Institution "+id); institution.setVerified(true); institution.setState(state); institution.setCountry("India");
        University university=new University();
        university.setId(id+100); university.setCode(universityCode); university.setName(universityCode);
        institution.setUniversity(university);
        return institution;
    }
    private Department department(Long id,Institution institution,String code) {
        Department department=new Department();department.setId(id);department.setCode(code);department.setInstitution(institution);return department;
    }
    private StudentProfile profile(Institution institution,Department department) {
        StudentProfile profile=new StudentProfile();profile.setInstitution(institution);profile.setDepartment(department);profile.setAcademicYear(2);profile.setCourse("B.E.");
        return profile;
    }
    private Event event(EventLevel level,Institution institution,Department department) {
        Event event=new Event();event.setLevel(level);event.setOrganizingInstitution(institution);event.setOrganizingDepartment(department);
        return event;
    }
}
