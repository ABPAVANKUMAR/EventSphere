package com.eventsphere.repository;
import com.eventsphere.entity.StudentProfile;
import com.eventsphere.entity.User;
import com.eventsphere.entity.Institution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
public interface StudentProfileRepository extends JpaRepository<StudentProfile,Long> {
    Optional<StudentProfile> findByUser(User user);
    List<StudentProfile> findByInstitution(Institution institution);
}
