package com.eventsphere.repository;
import com.eventsphere.entity.HeroNomination;
import com.eventsphere.entity.Institution;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HeroNominationRepository extends JpaRepository<HeroNomination,Long> {
    List<HeroNomination> findByNominatorOrderByCreatedAtDesc(User nominator);
    List<HeroNomination> findByNominee_Institution(Institution institution);
    boolean existsByNominatorAndNominee(User nominator, User nominee);
}
