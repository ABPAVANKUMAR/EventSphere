package com.eventsphere.service;

import com.eventsphere.entity.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventRecommendationServiceTest {
    private final EventRecommendationService recommendations =
            new EventRecommendationService(new EventEligibilityService());

    @Test
    void ranksEligibleEventsUsingProfileInterestsAndPreferences() {
        Institution institution=new Institution();
        institution.setId(1L);
        institution.setCountry("India");
        Department department=new Department();
        department.setId(2L);
        department.setInstitution(institution);
        StudentProfile profile=new StudentProfile();
        profile.setInstitution(institution);
        profile.setDepartment(department);
        profile.setInterests("coding");
        profile.setTechnicalSkills("Java");
        profile.setPreferredCategories("Hackathon");
        profile.setPreferredParticipationType("TEAM");

        Event event=new Event();
        event.setStatus(EventStatus.APPROVED);
        event.setLevel(EventLevel.INTER_COLLEGE);
        event.setOrganizingInstitution(institution);
        event.setParticipationType(ParticipationType.TEAM);
        event.setCategory(new EventCategory(1L,"Hackathon"));
        event.setName("Java Hackathon");
        event.setShortDescription("Build useful software");

        var result=recommendations.recommend(List.of(event),profile,4);

        assertEquals(1,result.size());
        assertTrue(result.get(0).score() >= 8);
        assertTrue(result.get(0).reason().contains("Preferred category: Hackathon"));
        assertTrue(result.get(0).reason().contains("Preferred participation: team"));
        assertTrue(result.get(0).reason().contains("java"));
    }

    @Test
    void excludesEventsTheStudentCannotRegisterFor() {
        Institution institution=new Institution();
        institution.setId(1L);
        institution.setCountry("India");
        Department studentDepartment=new Department();
        studentDepartment.setId(2L);
        studentDepartment.setInstitution(institution);
        Department eventDepartment=new Department();
        eventDepartment.setId(3L);
        eventDepartment.setInstitution(institution);
        StudentProfile profile=new StudentProfile();
        profile.setInstitution(institution);
        profile.setDepartment(studentDepartment);
        profile.setPreferredCategories("Technical");

        Event event=new Event();
        event.setStatus(EventStatus.APPROVED);
        event.setLevel(EventLevel.DEPARTMENT);
        event.setOrganizingInstitution(institution);
        event.setOrganizingDepartment(eventDepartment);
        event.setParticipationType(ParticipationType.INDIVIDUAL);
        event.setCategory(new EventCategory(2L,"Technical"));
        event.setName("Technical Showcase");

        assertTrue(recommendations.recommend(List.of(event),profile,4).isEmpty());
    }
}
