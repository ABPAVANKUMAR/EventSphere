package com.eventsphere.config;

import com.eventsphere.entity.ApplicationStatus;
import com.eventsphere.repository.OrganizerProfileRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class OrganizerStatusBackfill implements CommandLineRunner {

    private final OrganizerProfileRepository organizers;
    private final TransactionTemplate transactions;

    public OrganizerStatusBackfill(OrganizerProfileRepository organizers, PlatformTransactionManager transactionManager) {
        this.organizers = organizers;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(String... args) {
        transactions.executeWithoutResult(status -> {
            organizers.findAll().forEach(profile -> {
                if (profile.getStatus() == null) {
                    if (profile.isApproved()) {
                        profile.setStatus(ApplicationStatus.APPROVED);
                    } else if (profile.getRejectionReason() != null && !profile.getRejectionReason().isBlank()) {
                        profile.setStatus(ApplicationStatus.REJECTED);
                    } else {
                        profile.setStatus(ApplicationStatus.PENDING);
                    }
                    organizers.save(profile);
                }
            });
        });
    }
}
