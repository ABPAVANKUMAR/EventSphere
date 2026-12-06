package com.eventsphere.repository;
import com.eventsphere.entity.User;
import com.eventsphere.entity.XPTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface XPTransactionRepository extends JpaRepository<XPTransaction,Long> {
    List<XPTransaction> findByStudent(User student);
    boolean existsByStudentAndRewardKey(User student, String rewardKey);
}
