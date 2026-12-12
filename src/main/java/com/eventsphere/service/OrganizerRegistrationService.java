package com.eventsphere.service;

import com.eventsphere.dto.OrganizerRegistrationForm;
import com.eventsphere.entity.Department;
import com.eventsphere.entity.Institution;
import com.eventsphere.entity.OrganizerProfile;
import com.eventsphere.entity.User;
import com.eventsphere.repository.DepartmentRepository;
import com.eventsphere.repository.InstitutionRepository;
import com.eventsphere.repository.OrganizerProfileRepository;
import com.eventsphere.repository.RoleRepository;
import com.eventsphere.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class OrganizerRegistrationService {
    private final UserRepository users;
    private final InstitutionRepository institutions;
    private final DepartmentRepository departments;
    private final RoleRepository roles;
    private final OrganizerProfileRepository organizers;
    private final PasswordEncoder passwordEncoder;

    public OrganizerRegistrationService(UserRepository users, InstitutionRepository institutions,
                                        DepartmentRepository departments, RoleRepository roles,
                                        OrganizerProfileRepository organizers, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.institutions = institutions;
        this.departments = departments;
        this.roles = roles;
        this.organizers = organizers;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public OrganizerProfile register(OrganizerRegistrationForm form) {
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        Institution institution = institutions.findById(form.getInstitutionId())
                .orElseThrow(() -> new IllegalArgumentException("Select a valid institution."));
        Department department = departments.findById(form.getDepartmentId())
                .orElseThrow(() -> new IllegalArgumentException("Select a valid department."));
        if (department.getInstitution() == null
                || !institution.getId().equals(department.getInstitution().getId())) {
            throw new IllegalArgumentException("The selected department does not belong to that institution.");
        }

        roles.findByName("ORGANIZER")
                .orElseThrow(() -> new IllegalStateException("Organizer role has not been initialized."));
        User user = new User();
        user.setFullName(form.getFullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        user.setInstitution(institution);
        user.setPhone(form.getPhone().trim());
        user = users.saveAndFlush(user);

        OrganizerProfile profile = new OrganizerProfile();
        profile.setUser(user);
        profile.setInstitution(institution);
        profile.setDepartment(department);
        profile.setApplicationReason(form.getApplicationReason().trim());
        profile.setStatus(com.eventsphere.entity.ApplicationStatus.PENDING);
        return organizers.saveAndFlush(profile);
    }
}
