package com.eventsphere.service;

import com.eventsphere.entity.ApplicationStatus;
import com.eventsphere.entity.OrganizerProfile;
import com.eventsphere.entity.Role;
import com.eventsphere.repository.OrganizerProfileRepository;
import com.eventsphere.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizerApprovalService {
    private final OrganizerProfileRepository organizers;
    private final RoleRepository roles;

    public OrganizerApprovalService(OrganizerProfileRepository organizers, RoleRepository roles) {
        this.organizers = organizers;
        this.roles = roles;
    }

    @Transactional
    public OrganizerProfile approve(Long profileId) {
        OrganizerProfile profile = organizers.findById(profileId).orElseThrow();
        Role organizerRole = roles.findByName("ORGANIZER")
                .orElseThrow(() -> new IllegalStateException("Organizer role has not been initialized."));
        profile.getUser().getRoles().add(organizerRole);
        profile.setStatus(ApplicationStatus.APPROVED);
        profile.setRejectionReason(null);
        return organizers.save(profile);
    }

    @Transactional
    public OrganizerProfile reject(Long profileId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A rejection reason is required.");
        }
        OrganizerProfile profile = organizers.findById(profileId).orElseThrow();
        if (profile.isEffectivelyApproved()) {
            throw new IllegalArgumentException("An approved organizer cannot be rejected as a pending applicant.");
        }
        profile.getUser().getRoles().removeIf(role -> "ORGANIZER".equals(role.getName()));
        profile.setStatus(ApplicationStatus.REJECTED);
        profile.setRejectionReason(reason.trim());
        return organizers.save(profile);
    }
}
