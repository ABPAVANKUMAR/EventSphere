package com.eventsphere.service;

import com.eventsphere.entity.*;
import com.eventsphere.repository.InstitutionAdminProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InstitutionScopeServiceTest {
    @Test
    void rejectsInstitutionAdminFromAnotherInstitution() {
        InstitutionAdminProfileRepository repository = mock(InstitutionAdminProfileRepository.class);
        InstitutionScopeService service = new InstitutionScopeService(repository);
        Institution own = institution(1L);
        Institution other = institution(2L);
        User admin = new User();
        InstitutionAdminProfile profile = new InstitutionAdminProfile();
        profile.setInstitution(own);
        profile.setApproved(true);
        when(repository.findByUser(admin)).thenReturn(Optional.of(profile));

        assertThrows(AccessDeniedException.class, () -> service.requireInstitutionMatch(admin, other));
    }

    @Test
    void acceptsApprovedInstitutionAdminForOwnedInstitution() {
        InstitutionAdminProfileRepository repository = mock(InstitutionAdminProfileRepository.class);
        InstitutionScopeService service = new InstitutionScopeService(repository);
        Institution own = institution(1L);
        User admin = new User();
        InstitutionAdminProfile profile = new InstitutionAdminProfile();
        profile.setInstitution(own);
        profile.setApproved(true);
        when(repository.findByUser(admin)).thenReturn(Optional.of(profile));

        assertEquals(own, service.requireInstitution(admin));
    }

    private Institution institution(Long id) {
        Institution institution = new Institution();
        institution.setId(id);
        return institution;
    }
}
