package com.bank.corebanking_prod.feature.audit.controller;

import com.bank.corebanking_prod.feature.audit.model.dto.AuditEventDto;
import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import com.bank.corebanking_prod.feature.audit.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/audit-events")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('AUDITOR', 'ADMIN')")
    public ResponseEntity<Page<AuditEventDto.Response>> searchAuditEvents(
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) AuditOutcome outcome,
            @RequestParam(required = false) Long actorId,
            @RequestParam(required = false) String resourceReference,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<AuditEventDto.Response> results = auditService.searchAuditEvents(
                eventType, outcome, actorId, resourceReference, from, to, page, size
        );
        return ResponseEntity.ok(results);
    }
}
