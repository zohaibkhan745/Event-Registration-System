package com.conference.registration;

import com.conference.records.RecordStore;
import com.conference.records.RegistrationRecord;
import com.conference.records.RegistrationStatus;
import com.conference.session.SessionManager;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Core domain processor enforcing duplicate checks, session capacity limits,
 * cancellation seat reclamation, and registration record generation.
 */
public final class RegistrationProcessor {

    private static final String LOCK_KEY_DELIMITER = "::";

    private final SessionManager sessionManager;
    private final RecordStore recordStore;
    private final ConcurrentHashMap<String, ReentrantLock> participantSessionLocks = new ConcurrentHashMap<>();

    public RegistrationProcessor(SessionManager sessionManager, RecordStore recordStore) {
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager must not be null");
        this.recordStore = Objects.requireNonNull(recordStore, "recordStore must not be null");
    }

    /**
     * Processes a single registration request in a thread-safe manner.
     */
    public RegistrationResult process(RegistrationRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        Participant participant = request.getParticipant();
        String sessionId = request.getSessionId();

        if (sessionManager.findSession(sessionId).isEmpty()) {
            return recordOutcome(
                    request,
                    RegistrationStatus.REJECTED_INVALID_SESSION,
                    "Session does not exist: " + sessionId);
        }

        return withParticipantSessionLock(participant.getParticipantId(), sessionId, () -> {
            if (recordStore.hasConfirmedRegistration(participant.getParticipantId(), sessionId)) {
                return recordOutcome(
                        request,
                        RegistrationStatus.REJECTED_DUPLICATE,
                        "Duplicate registration: participant already holds a confirmed seat");
            }

            if (!sessionManager.tryAcquireSeat(sessionId)) {
                return recordOutcome(
                        request,
                        RegistrationStatus.REJECTED_SESSION_FULL,
                        "Session capacity reached for session: " + sessionId);
            }

            return confirmSeatWithRollbackGuard(request, sessionId);
        });
    }

    /**
     * Cancels an active confirmed registration and releases the reserved session seat.
     */
    public RegistrationResult cancel(String participantId, String sessionId) {
        return withParticipantSessionLock(participantId, sessionId, () -> {
            RegistrationRecord existing = recordStore.findConfirmedRegistration(participantId, sessionId)
                    .orElseThrow(() -> new IllegalStateException(
                            "No active confirmed registration found for participant " + participantId
                                    + " in session " + sessionId));

            Instant now = Instant.now();
            String message = "Registration cancelled and seat released for session: " + sessionId;
            RegistrationRecord updated = existing.withStatus(RegistrationStatus.CANCELLED, message, now);
            recordStore.save(updated);
            sessionManager.releaseSeat(sessionId);

            return new RegistrationResult(
                    "CANCEL-" + UUID.randomUUID(),
                    updated.getRecordId(),
                    participantId,
                    sessionId,
                    RegistrationStatus.CANCELLED,
                    message,
                    now);
        });
    }

    private <T> T withParticipantSessionLock(String participantId, String sessionId, Supplier<T> action) {
        String lockKey = participantId + LOCK_KEY_DELIMITER + sessionId;
        ReentrantLock keyLock = participantSessionLocks.computeIfAbsent(lockKey, k -> new ReentrantLock());
        keyLock.lock();
        try {
            return action.get();
        } finally {
            keyLock.unlock();
        }
    }

    private RegistrationResult confirmSeatWithRollbackGuard(RegistrationRequest request, String sessionId) {
        boolean recorded = false;
        try {
            RegistrationResult confirmed = recordOutcome(
                    request,
                    RegistrationStatus.CONFIRMED,
                    "Registration confirmed for session: " + sessionId);
            recorded = true;
            return confirmed;
        } finally {
            if (!recorded) {
                sessionManager.releaseSeat(sessionId);
            }
        }
    }

    private RegistrationResult recordOutcome(
            RegistrationRequest request,
            RegistrationStatus status,
            String message) {
        Instant now = Instant.now();
        Participant participant = request.getParticipant();
        String recordId = "REC-" + UUID.randomUUID();
        RegistrationRecord record = new RegistrationRecord(
                recordId,
                participant.getParticipantId(),
                participant.getFullName(),
                participant.getEmail(),
                request.getSessionId(),
                status,
                message,
                now);
        recordStore.save(record);
        return new RegistrationResult(
                request.getRequestId(),
                recordId,
                participant.getParticipantId(),
                request.getSessionId(),
                status,
                message,
                now);
    }
}
