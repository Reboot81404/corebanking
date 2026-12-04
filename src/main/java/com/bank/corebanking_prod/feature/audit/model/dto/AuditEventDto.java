package com.bank.corebanking_prod.feature.audit.model.dto;

import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;

import java.time.Instant;

public class AuditEventDto {

    private AuditEventDto() {}

    public static class Response {
        private String eventId;
        private String eventType;
        private Instant eventTimestamp;
        private AuditOutcome outcome;
        private Long actorId;
        private String actorUsername;
        private String resourceType;
        private String resourceReference;
        private String correlationId;
        private String details;

        public Response() {}

        public Response(
                String eventId,
                String eventType,
                Instant eventTimestamp,
                AuditOutcome outcome,
                Long actorId,
                String actorUsername,
                String resourceType,
                String resourceReference,
                String correlationId,
                String details) {
            this.eventId = eventId;
            this.eventType = eventType;
            this.eventTimestamp = eventTimestamp;
            this.outcome = outcome;
            this.actorId = actorId;
            this.actorUsername = actorUsername;
            this.resourceType = resourceType;
            this.resourceReference = resourceReference;
            this.correlationId = correlationId;
            this.details = details;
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
}
