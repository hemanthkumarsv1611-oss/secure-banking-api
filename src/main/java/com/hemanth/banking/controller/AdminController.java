package com.hemanth.banking.controller;

import com.hemanth.banking.dto.AccountResponse;
import com.hemanth.banking.entity.AuditLog;
import com.hemanth.banking.repository.AuditLogRepository;
import com.hemanth.banking.service.AccountService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Only users with the ADMIN role reach these endpoints (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AccountService accountService;
    private final AuditLogRepository auditLogRepository;

    public AdminController(AccountService accountService, AuditLogRepository auditLogRepository) {
        this.accountService = accountService;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping("/accounts")
    public List<AccountResponse> allAccounts() {
        return accountService.getAllAccounts();
    }

    /** Latest 100 audit entries, or all entries of one user with ?actor=email */
    @GetMapping("/audit-logs")
    public List<AuditLog> auditLogs(@RequestParam(required = false) String actor) {
        return actor == null
                ? auditLogRepository.findTop100ByOrderByCreatedAtDescIdDesc()
                : auditLogRepository.findByActorOrderByCreatedAtDesc(actor);
    }
}
