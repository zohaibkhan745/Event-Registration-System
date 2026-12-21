package com.conference.registration;

import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Producer component in the Producer-Consumer registration pipeline.
 * Accepts incoming registration and cancellation requests and places them onto the bounded
 * {@link BlockingQueue}, returning a {@link CompletableFuture} immediately.
 */
public final class RegistrationProducer {

    private static final long ENQUEUE_TIMEOUT_SECONDS = 5L;

    private final BlockingQueue<QueuedRegistrationTask> queue;
    private final AtomicBoolean acceptingRequests;

    public RegistrationProducer(BlockingQueue<QueuedRegistrationTask> queue, AtomicBoolean acceptingRequests) {
        this.queue = Objects.requireNonNull(queue, "queue must not be null");
        this.acceptingRequests = Objects.requireNonNull(acceptingRequests, "acceptingRequests must not be null");
    }

    public CompletableFuture<RegistrationResult> produce(RegistrationRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        CompletableFuture<RegistrationResult> resultFuture = new CompletableFuture<>();
        return enqueueTask(QueuedRegistrationTask.of(request, resultFuture), resultFuture);
    }

    public CompletableFuture<RegistrationResult> produceCancellation(String participantId, String sessionId) {
        if (participantId == null || participantId.isBlank() || sessionId == null || sessionId.isBlank()) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("participantId and sessionId must not be null or blank"));
        }
        CompletableFuture<RegistrationResult> resultFuture = new CompletableFuture<>();
        return enqueueTask(QueuedRegistrationTask.cancelOf(participantId, sessionId, resultFuture), resultFuture);
    }

    private CompletableFuture<RegistrationResult> enqueueTask(
            QueuedRegistrationTask task,
            CompletableFuture<RegistrationResult> resultFuture) {
        if (!acceptingRequests.get()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Registration service is shutting down and not accepting requests"));
        }
        try {
            boolean accepted = queue.offer(task, ENQUEUE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!accepted) {
                resultFuture.completeExceptionally(
                        new IllegalStateException("Registration queue timed out under backpressure"));
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            resultFuture.completeExceptionally(ex);
        }
        return resultFuture;
    }
}
