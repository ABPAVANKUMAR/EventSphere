package com.eventsphere.repository;
import com.eventsphere.entity.StudentProfile;
import com.eventsphere.entity.User;
import com.eventsphere.entity.Institution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;
public interface StudentProfileRepository extends JpaRepository<StudentProfile,Long> {
    Optional<StudentProfile> findByUser(User user);
    List<StudentProfile> findByInstitution(Institution institution);

    @EntityGraph(attributePaths = {"user.roles", "institution", "department"})
    @Query("select distinct profile from StudentProfile profile join profile.user user join user.roles role "
            + "where user.active = true and role.name = :roleName")
    List<StudentProfile> findActiveByRoleName(@Param("roleName") String roleName);
}
