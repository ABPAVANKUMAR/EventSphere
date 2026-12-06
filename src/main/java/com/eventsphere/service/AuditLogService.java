package com.eventsphere.service;

import com.eventsphere.entity.AuditLog;
import com.eventsphere.entity.User;
import com.eventsphere.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {
    private final AuditLogRepository auditLogs;

    public AuditLogService(AuditLogRepository auditLogs) {
        this.auditLogs = auditLogs;
    }

    @Transactional
    public AuditLog record(User actor, String action, String targetType, Long targetId, String details) {
        if (actor == null || action == null || targetType == null || targetId == null) {
            throw new IllegalArgumentException("Audit actor, action, and target are required");
        }
        AuditLog entry = new AuditLog();
        entry.setActor(actor);
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetails(details == null || details.length() <= 1000
                ? details
                : details.substring(0, 1000));
        return auditLogs.save(entry);
    }
}
