package com.repairbook.audit.application;

import com.repairbook.audit.domain.AuditLog;
import com.repairbook.audit.infrastructure.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
            Long actorId,
            String action,
            String entityType,
            Long entityId,
            Map<String, Object> before,
            Map<String, Object> after,
            String reason
    ) {
        AuditLog log = new AuditLog(actorId, action, entityType, entityId, before, after, reason);
        auditLogRepository.save(log);
    }
}

