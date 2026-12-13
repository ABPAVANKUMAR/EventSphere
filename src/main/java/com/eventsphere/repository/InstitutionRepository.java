package com.eventsphere.repository;
import com.eventsphere.entity.Institution;
import com.eventsphere.entity.University;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface InstitutionRepository extends JpaRepository<Institution,Long> {
    List<Institution> findByUniversity(University university);
    List<Institution> findByVerifiedTrue();
}
