package com.conference.registration;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable request produced when a participant applies for a session seat.
 */
public final class RegistrationRequest {

    private final String requestId;
    private final Participant participant;
    private final String sessionId;
    private final Instant submittedAt;

    public RegistrationRequest(Participant participant, String sessionId) {
        this(UUID.randomUUID().toString(), participant, sessionId, Instant.now());
    }

    public RegistrationRequest(String requestId, Participant participant, String sessionId, Instant submittedAt) {
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("requestId must not be null or blank");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be null or blank");
        }
        this.requestId = requestId.trim();
        this.participant = Objects.requireNonNull(participant, "participant must not be null");
        this.sessionId = sessionId.trim();
        this.submittedAt = Objects.requireNonNull(submittedAt, "submittedAt must not be null");
    }

    public String getRequestId() {
        return requestId;
    }

    public Participant getParticipant() {
        return participant;
    }

    public String getSessionId() {
        return sessionId;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
