package com.eventsphere.service;

import com.eventsphere.entity.*;
import org.springframework.stereotype.Service;

@Service
public class EventEligibilityService {
    public boolean isEligible(Event event, StudentProfile profile) {
        try {
            requireEligible(event, profile);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public void requireEligible(Event event, StudentProfile profile) {
        if (profile == null) throw new IllegalArgumentException("Student profile is required");
        if (profile.getInstitution() == null || profile.getDepartment() == null)
            throw new IllegalArgumentException("Institution and department are required");
        if (!profile.getInstitution().getId().equals(profile.getDepartment().getInstitution().getId()))
            throw new IllegalArgumentException("Student department is not affiliated with the student institution");

        if (event.getAcademicYear() != null
                && (profile.getAcademicYear() == null || !event.getAcademicYear().equals(profile.getAcademicYear())))
            throw new IllegalArgumentException("Academic year is not eligible");
        if (!event.getEligibleAcademicYears().isEmpty()
                && (profile.getAcademicYear() == null || !event.getEligibleAcademicYears().contains(profile.getAcademicYear())))
            throw new IllegalArgumentException("Academic year is not eligible");
        if (!event.getEligibleCourses().isEmpty()
                && (profile.getCourse() == null || !event.getEligibleCourses().contains(profile.getCourse().trim())))
            throw new IllegalArgumentException("Course is not eligible");

        switch (event.getLevel()) {
            case DEPARTMENT -> requireDepartment(event, profile);
            case INTER_DEPARTMENT -> requireInterDepartment(event, profile);
            case INTRA_COLLEGE -> requireIntraCollege(event, profile);
            case INTER_COLLEGE -> requireInterCollege(event, profile);
            case UNIVERSITY -> requireUniversity(event, profile);
            case STATE -> requireState(event, profile);
            case NATIONAL -> requireNational(event, profile);
            case INTERNATIONAL -> requireInternational(event, profile);
        }
    }

    private void requireDepartment(Event event, StudentProfile profile) {
        if (event.getOrganizingDepartment() == null)
            throw new IllegalArgumentException("Department event has no organizing department");
        if (!event.getOrganizingDepartment().getId().equals(profile.getDepartment().getId()))
            throw new IllegalArgumentException("Student is not from the organizing department");
    }

    private void requireInterDepartment(Event event, StudentProfile profile) {
        if (!event.getOrganizingInstitution().getId().equals(profile.getInstitution().getId()))
            throw new IllegalArgumentException("Inter-department events are restricted to the organizing institution");
        if (!event.getEligibleDepartments().isEmpty()
                && !event.getEligibleDepartments().contains(profile.getDepartment()))
            throw new IllegalArgumentException("Student department is not eligible");
    }

    private void requireIntraCollege(Event event, StudentProfile profile) {
        if (!event.getOrganizingInstitution().getId().equals(profile.getInstitution().getId()))
            throw new IllegalArgumentException("Student is not from the organizing institution");
    }

    private void requireInterCollege(Event event, StudentProfile profile) {
        if (!event.getEligibleInstitutions().isEmpty()
                && !event.getEligibleInstitutions().contains(profile.getInstitution()))
            throw new IllegalArgumentException("Student institution is not eligible");
    }

    private void requireUniversity(Event event, StudentProfile profile) {
        Institution studentInstitution = profile.getInstitution();
        if (studentInstitution.getUniversity() == null)
            throw new IllegalArgumentException("Student institution has no university affiliation");
        if (!event.getEligibleUniversities().isEmpty()
                && !event.getEligibleUniversities().contains(studentInstitution.getUniversity()))
            throw new IllegalArgumentException("Student university is not eligible");
    }

    private void requireState(Event event, StudentProfile profile) {
        if (event.getState() != null && !event.getState().trim().equalsIgnoreCase(profile.getInstitution().getState()))
            throw new IllegalArgumentException("Student institution is outside the event state");
    }

    private void requireNational(Event event, StudentProfile profile) {
        String country = profile.getInstitution().getCountry();
        if (country == null) country = "India";
        if (!"India".equalsIgnoreCase(country))
            throw new IllegalArgumentException("National event is restricted to Indian institutions");
    }

    private void requireInternational(Event event, StudentProfile profile) {
        if (!event.getEligibleInstitutions().isEmpty()
                && !event.getEligibleInstitutions().contains(profile.getInstitution()))
            throw new IllegalArgumentException("Student institution is not eligible");
        if (!event.getEligibleUniversities().isEmpty()
                && (profile.getInstitution().getUniversity() == null
                    || !event.getEligibleUniversities().contains(profile.getInstitution().getUniversity())))
            throw new IllegalArgumentException("Student university is not eligible");
    }
}
