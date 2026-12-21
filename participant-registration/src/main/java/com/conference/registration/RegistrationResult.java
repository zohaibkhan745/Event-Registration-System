package com.conference.registration;

import com.conference.records.RegistrationStatus;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable result returned asynchronously via {@link java.util.concurrent.CompletableFuture}
 * once a consumer thread finishes processing a {@link RegistrationRequest}.
 */
public final class RegistrationResult {

    private final String requestId;
    private final String recordId;
    private final String participantId;
    private final String sessionId;
    private final RegistrationStatus status;
    private final String message;
    private final Instant processedAt;

    public RegistrationResult(
            String requestId,
            String recordId,
            String participantId,
            String sessionId,
            RegistrationStatus status,
            String message,
            Instant processedAt) {
        this.requestId = Objects.requireNonNull(requestId, "requestId must not be null");
        this.recordId = Objects.requireNonNull(recordId, "recordId must not be null");
        this.participantId = Objects.requireNonNull(participantId, "participantId must not be null");
        this.sessionId = Objects.requireNonNull(sessionId, "sessionId must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.message = Objects.requireNonNull(message, "message must not be null");
        this.processedAt = Objects.requireNonNull(processedAt, "processedAt must not be null");
    }

    public String getRequestId() {
        return requestId;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getParticipantId() {
        return participantId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public boolean isConfirmed() {
        return status == RegistrationStatus.CONFIRMED;
    }

    @Override
    public String toString() {
        return String.format("RegistrationResult[participant=%s, session=%s, status=%s, message=%s]",
                participantId, sessionId, status, message);
    }
}
