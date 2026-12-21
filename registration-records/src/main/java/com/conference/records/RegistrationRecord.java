package com.conference.records;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable registration record generated for every processed registration attempt.
 */
public final class RegistrationRecord {

    private final String recordId;
    private final String participantId;
    private final String participantName;
    private final String participantEmail;
    private final String sessionId;
    private final RegistrationStatus status;
    private final String message;
    private final Instant recordedAt;

    public RegistrationRecord(
            String recordId,
            String participantId,
            String participantName,
            String participantEmail,
            String sessionId,
            RegistrationStatus status,
            String message,
            Instant recordedAt) {
        this.recordId = requireNonBlank(recordId, "recordId");
        this.participantId = requireNonBlank(participantId, "participantId");
        this.participantName = requireNonBlank(participantName, "participantName");
        this.participantEmail = requireNonBlank(participantEmail, "participantEmail");
        this.sessionId = requireNonBlank(sessionId, "sessionId");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.message = Objects.requireNonNull(message, "message must not be null");
        this.recordedAt = Objects.requireNonNull(recordedAt, "recordedAt must not be null");
    }

    /**
     * Returns an updated immutable copy of this record with a new status and message.
     */
    public RegistrationRecord withStatus(RegistrationStatus newStatus, String newMessage, Instant updatedAt) {
        return new RegistrationRecord(
                recordId,
                participantId,
                participantName,
                participantEmail,
                sessionId,
                newStatus,
                newMessage,
                updatedAt);
    }

    public String getRecordId() {
        return recordId;
    }

    public String getParticipantId() {
        return participantId;
    }

    public String getParticipantName() {
        return participantName;
    }

    public String getParticipantEmail() {
        return participantEmail;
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

    public Instant getRecordedAt() {
        return recordedAt;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return String.format("RegistrationRecord[id=%s, participant=%s, session=%s, status=%s]",
                recordId, participantId, sessionId, status);
    }
}
