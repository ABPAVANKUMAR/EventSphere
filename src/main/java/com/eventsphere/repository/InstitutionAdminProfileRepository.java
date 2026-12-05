package com.eventsphere.repository;

import com.eventsphere.entity.Institution;
import com.eventsphere.entity.InstitutionAdminProfile;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InstitutionAdminProfileRepository extends JpaRepository<InstitutionAdminProfile, Long> {
    Optional<InstitutionAdminProfile> findByUser(User user);
    java.util.List<InstitutionAdminProfile> findByInstitution(Institution institution);
}
