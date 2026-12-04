package com.bank.corebanking_prod.feature.audit.model.entity;

import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36, updatable = false)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64, updatable = false)
    private String eventType;

    @Column(name = "event_timestamp", nullable = false, updatable = false)
    private Instant eventTimestamp;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20, updatable = false)
    private AuditOutcome outcome;

    @Column(name = "actor_id", updatable = false)
    private Long actorId;

    @Column(name = "actor_username", length = 100, updatable = false)
    private String actorUsername;

    @Column(name = "resource_type", length = 64, updatable = false)
    private String resourceType;

    @Column(name = "resource_reference", length = 128, updatable = false)
    private String resourceReference;

    @Column(name = "correlation_id", length = 64, updatable = false)
    private String correlationId;

    @Column(name = "details", length = 500, updatable = false)
    private String details;

    protected AuditEventEntity() {}

    public AuditEventEntity(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String actorUsername,
            String resourceType,
            String resourceReference,
            String correlationId,
            String details) {
        this.eventId = UUID.randomUUID().toString();
        this.eventType = eventType;
        this.eventTimestamp = Instant.now();
        this.outcome = outcome;
        this.actorId = actorId;
        this.actorUsername = actorUsername;
        this.resourceType = resourceType;
        this.resourceReference = resourceReference;
        this.correlationId = correlationId;
        this.details = details;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public Instant getEventTimestamp() {
        return eventTimestamp;
    }

    public AuditOutcome getOutcome() {
        return outcome;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getActorUsername() {
        return actorUsername;
    }

    public String getResourceType() {
        return resourceType;
    }

    public String getResourceReference() {
        return resourceReference;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getDetails() {
        return details;
    }
}
