package com.eventsphere.service;
import com.eventsphere.entity.*;
import com.eventsphere.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class XPService {
    private final XPTransactionRepository transactions;
    private final StudentProfileRepository profiles;
    public XPService(XPTransactionRepository transactions, StudentProfileRepository profiles) {
        this.transactions = transactions; this.profiles = profiles;
    }
    @Transactional
    public void award(User student, int xp, String reason, String rewardKey) {
        if (xp <= 0) throw new IllegalArgumentException("XP award must be positive");
        if (rewardKey == null || rewardKey.isBlank())
            throw new IllegalArgumentException("XP reward key is required");
        if (transactions.existsByStudentAndRewardKey(student, rewardKey)) return;
        StudentProfile profile = profiles.findByUser(student).orElseThrow();
        XPTransaction transaction = new XPTransaction();
        transaction.setStudent(student); transaction.setXp(xp); transaction.setReason(reason); transaction.setRewardKey(rewardKey);
        transactions.save(transaction);
        profile.setXp(profile.getXp() + xp);
        profiles.save(profile);
    }
}
