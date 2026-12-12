package com.eventsphere.service;

import com.eventsphere.entity.ApplicationStatus;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.OrganizerProfile;
import com.eventsphere.entity.Role;
import com.eventsphere.entity.User;
import com.eventsphere.repository.OrganizerProfileRepository;
import com.eventsphere.repository.RoleRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrganizerApprovalStatusTest {

    private OrganizerProfile newProfile(ApplicationStatus status) {
        User user = new User();
        user.setId(1L);
        OrganizerProfile profile = new OrganizerProfile();
        profile.setId(10L);
        profile.setUser(user);
        if (status != null) {
            profile.setStatus(status);
        }
        return profile;
    }

    private OrganizerApprovalService service(OrganizerProfile profile) {
        OrganizerProfileRepository organizers = mock(OrganizerProfileRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        when(organizers.findById(10L)).thenReturn(Optional.of(profile));
        when(organizers.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(roles.findByName("ORGANIZER")).thenReturn(Optional.of(new Role("ORGANIZER")));
        return new OrganizerApprovalService(organizers, roles);
    }

    @Test
    void approveSetsApprovedStatusAndGrantsRole() {
        OrganizerProfile profile = newProfile(ApplicationStatus.PENDING);
        service(profile).approve(10L);
        assertEquals(ApplicationStatus.APPROVED, profile.getStatus());
        assertTrue(profile.isApproved());
        assertTrue(profile.isEffectivelyApproved());
        assertTrue(profile.getUser().getRoles().stream().anyMatch(r -> r.getName().equals("ORGANIZER")));
    }

    @Test
    void rejectSetsRejectedStatusStoresReasonAndRevokesRole() {
        OrganizerProfile profile = newProfile(ApplicationStatus.PENDING);
        profile.getUser().getRoles().add(new Role("ORGANIZER"));
        service(profile).reject(10L, "  Insufficient details  ");
        assertEquals(ApplicationStatus.REJECTED, profile.getStatus());
        assertFalse(profile.isApproved());
        assertFalse(profile.isEffectivelyApproved());
        assertEquals("Insufficient details", profile.getRejectionReason());
        assertTrue(profile.getUser().getRoles().stream().noneMatch(r -> r.getName().equals("ORGANIZER")));
    }

    @Test
    void approvedOrganizerCannotBeRejectedAsPendingApplicant() {
        OrganizerProfile profile = newProfile(ApplicationStatus.APPROVED);
        assertThrows(IllegalArgumentException.class, () -> service(profile).reject(10L, "reason"));
    }

    @Test
    void legacyBooleanIsFallbackWhenStatusMissing() {
        OrganizerProfile approved = newProfile(null);
        approved.setApproved(true);
        assertTrue(approved.isEffectivelyApproved());
        OrganizerProfile pending = newProfile(null);
        pending.setApproved(false);
        assertFalse(pending.isEffectivelyApproved());
    }

    @Test
    void eventStatusLifecycleHelpers() {
        assertTrue(EventStatus.APPROVED.isPublic());
        assertTrue(EventStatus.APPROVED.isRegisterable());
        assertTrue(EventStatus.PUBLISHED.isRegisterable());
        assertTrue(EventStatus.REGISTRATION_OPEN.isRegisterable());
        assertTrue(EventStatus.REGISTRATION_CLOSED.isPublic());
        assertFalse(EventStatus.REGISTRATION_CLOSED.isRegisterable());
        assertFalse(EventStatus.DRAFT.isPublic());
        assertFalse(EventStatus.PENDING_APPROVAL.isPublic());
        assertFalse(EventStatus.COMPLETED.isPublic());
        assertFalse(EventStatus.CANCELLED.isRegisterable());
    }
}
