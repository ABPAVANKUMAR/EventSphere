package com.eventsphere.service;

import com.eventsphere.dto.StudentRegistrationForm;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class StudentRegistrationService {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final InstitutionRepository institutions;
    private final DepartmentRepository departments;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public StudentRegistrationService(UserRepository users, StudentProfileRepository profiles,
                                     InstitutionRepository institutions, DepartmentRepository departments,
                                     RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.users=users;
        this.profiles=profiles;
        this.institutions=institutions;
        this.departments=departments;
        this.roles=roles;
        this.passwordEncoder=passwordEncoder;
    }

    @Transactional
    public StudentProfile register(StudentRegistrationForm form) {
        String email=form.getEmail().trim().toLowerCase(Locale.ROOT);
        if(users.findByEmailIgnoreCase(email).isPresent())
            throw new IllegalArgumentException("An account with this email already exists.");

        Institution institution=institutions.findById(form.getInstitutionId())
                .orElseThrow(() -> new IllegalArgumentException("Select a valid institution."));
        Department department=departments.findById(form.getDepartmentId())
                .orElseThrow(() -> new IllegalArgumentException("Select a valid department."));
        if(department.getInstitution()==null
                || !institution.getId().equals(department.getInstitution().getId()))
            throw new IllegalArgumentException("The selected department does not belong to that institution.");

        Role studentRole=roles.findByName("STUDENT")
                .orElseThrow(() -> new IllegalStateException("Student role has not been initialized."));
        User user=new User();
        user.setEmail(email);
        user.setFullName(form.getFullName().trim());
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        user.setInstitution(institution);
        user.setPhone(blankToNull(form.getPhone()));
        user.getRoles().add(studentRole);
        user=users.saveAndFlush(user);

        StudentProfile profile=new StudentProfile();
        profile.setUser(user);
        profile.setInstitution(institution);
        profile.setDepartment(department);
        profile.setCourse(blankToNull(form.getCourse()));
        profile.setPhone(blankToNull(form.getPhone()));
        profile.setAcademicYear(1);
        return profiles.saveAndFlush(profile);
    }

    private String blankToNull(String value) {
        return value==null || value.isBlank() ? null : value.trim();
    }
}
