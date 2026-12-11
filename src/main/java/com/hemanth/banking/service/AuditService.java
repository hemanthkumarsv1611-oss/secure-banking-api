package com.hemanth.banking.service;

import com.hemanth.banking.entity.AuditLog;
import com.hemanth.banking.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the audit trail.
 *
 * recordSuccess() joins the caller's transaction: if the business operation rolls back, its
 * "success" entry disappears with it, which is correct.
 *
 * recordFailure() uses REQUIRES_NEW: it runs in its own, separate transaction that commits
 * immediately. So even when the transfer itself rolls back, the record of the failed
 * attempt is kept.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void recordSuccess(String actor, String action, String details) {
        auditLogRepository.save(new AuditLog(actor, action, details, true));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String actor, String action, String details) {
        auditLogRepository.save(new AuditLog(actor, action, details, false));
    }
}
