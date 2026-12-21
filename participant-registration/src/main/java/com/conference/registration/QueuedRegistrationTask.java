package com.conference.registration;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Envelope placed on the Producer-Consumer {@link java.util.concurrent.BlockingQueue}
 * pairing an operation (registration, cancellation, or shutdown poison pill) with its completion future.
 */
final class QueuedRegistrationTask {

    enum TaskType {
        REGISTER,
        CANCEL,
        POISON_PILL
    }

    private final TaskType taskType;
    private final RegistrationRequest request;
    private final String participantId;
    private final String sessionId;
    private final CompletableFuture<RegistrationResult> resultFuture;

    private QueuedRegistrationTask(
            TaskType taskType,
            RegistrationRequest request,
            String participantId,
            String sessionId,
            CompletableFuture<RegistrationResult> resultFuture) {
        this.taskType = taskType;
        this.request = request;
        this.participantId = participantId;
        this.sessionId = sessionId;
        this.resultFuture = resultFuture;
    }

    static QueuedRegistrationTask of(
            RegistrationRequest request,
            CompletableFuture<RegistrationResult> future) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(future, "future must not be null");
        return new QueuedRegistrationTask(TaskType.REGISTER, request, null, null, future);
    }

    static QueuedRegistrationTask cancelOf(
            String participantId,
            String sessionId,
            CompletableFuture<RegistrationResult> future) {
        Objects.requireNonNull(participantId, "participantId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(future, "future must not be null");
        return new QueuedRegistrationTask(TaskType.CANCEL, null, participantId.trim(), sessionId.trim(), future);
    }

    static QueuedRegistrationTask poisonPill() {
        return new QueuedRegistrationTask(TaskType.POISON_PILL, null, null, null, null);
    }

    boolean isPoisonPill() {
        return taskType == TaskType.POISON_PILL;
    }

    TaskType getTaskType() {
        return taskType;
    }

    RegistrationRequest getRequest() {
        return request;
    }

    String getParticipantId() {
        return participantId;
    }

    String getSessionId() {
        return sessionId;
    }

    CompletableFuture<RegistrationResult> getResultFuture() {
        return resultFuture;
    }
}
