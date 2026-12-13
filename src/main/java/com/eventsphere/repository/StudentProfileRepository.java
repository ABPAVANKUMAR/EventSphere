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

    @Query("select profile from StudentProfile profile join profile.user user where user.active = true order by profile.xp desc")
    List<StudentProfile> findTopStudentsByXp(org.springframework.data.domain.Pageable pageable);

    @Query("select profile.institution, sum(profile.xp) from StudentProfile profile join profile.user user "
            + "where user.active = true and profile.institution is not null group by profile.institution order by sum(profile.xp) desc")
    List<Object[]> findCollegeXpTotals(org.springframework.data.domain.Pageable pageable);

    @Query("select profile.institution.university, sum(profile.xp) from StudentProfile profile join profile.user user "
            + "where user.active = true and profile.institution is not null and profile.institution.university is not null "
            + "group by profile.institution.university order by sum(profile.xp) desc")
    List<Object[]> findUniversityXpTotals(org.springframework.data.domain.Pageable pageable);
}
