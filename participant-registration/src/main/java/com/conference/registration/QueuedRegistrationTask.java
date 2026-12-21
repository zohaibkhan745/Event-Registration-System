package com.conference.registration;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Envelope placed on the Producer-Consumer {@link java.util.concurrent.BlockingQueue}
 * pairing a {@link RegistrationRequest} with its completion future.
 */
final class QueuedRegistrationTask {

    private final RegistrationRequest request;
    private final CompletableFuture<RegistrationResult> resultFuture;
    private final boolean poisonPill;

    private QueuedRegistrationTask(
            RegistrationRequest request,
            CompletableFuture<RegistrationResult> resultFuture,
            boolean poisonPill) {
        this.request = request;
        this.resultFuture = resultFuture;
        this.poisonPill = poisonPill;
    }

    static QueuedRegistrationTask of(
            RegistrationRequest request,
            CompletableFuture<RegistrationResult> future) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(future, "future must not be null");
        return new QueuedRegistrationTask(request, future, false);
    }

    static QueuedRegistrationTask poisonPill() {
        return new QueuedRegistrationTask(null, null, true);
    }

    boolean isPoisonPill() {
        return poisonPill;
    }

    RegistrationRequest getRequest() {
        return request;
    }

    CompletableFuture<RegistrationResult> getResultFuture() {
        return resultFuture;
    }
}
