package com.eventsphere.service;

import com.eventsphere.entity.Institution;
import com.eventsphere.entity.InstitutionAdminProfile;
import com.eventsphere.entity.User;
import com.eventsphere.repository.InstitutionAdminProfileRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class InstitutionScopeService {
    private final InstitutionAdminProfileRepository institutionAdmins;

    public InstitutionScopeService(InstitutionAdminProfileRepository institutionAdmins) {
        this.institutionAdmins = institutionAdmins;
    }

    public Institution requireInstitution(User admin) {
        InstitutionAdminProfile profile = institutionAdmins.findByUser(admin)
                .orElseThrow(() -> new AccessDeniedException("Institution administrator profile is not assigned"));
        if (!profile.isApproved()) {
            throw new AccessDeniedException("Institution administrator is not approved");
        }
        return profile.getInstitution();
    }

    public void requireInstitutionMatch(User admin, Institution target) {
        Institution institution = requireInstitution(admin);
        if (target == null || !institution.getId().equals(target.getId())) {
            throw new AccessDeniedException("The record belongs to another institution");
        }
    }
}
