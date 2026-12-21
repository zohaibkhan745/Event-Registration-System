package com.conference.registration;

import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Producer component in the Producer-Consumer registration pipeline.
 * Accepts incoming {@link RegistrationRequest} instances and places them onto the bounded
 * {@link BlockingQueue}, returning a {@link CompletableFuture} to the caller immediately.
 */
public class RegistrationProducer {

    private static final long ENQUEUE_TIMEOUT_SECONDS = 5L;

    private final BlockingQueue<QueuedRegistrationTask> queue;
    private final AtomicBoolean acceptingRequests;

    public RegistrationProducer(BlockingQueue<QueuedRegistrationTask> queue, AtomicBoolean acceptingRequests) {
        this.queue = Objects.requireNonNull(queue, "queue must not be null");
        this.acceptingRequests = Objects.requireNonNull(acceptingRequests, "acceptingRequests must not be null");
    }

    /**
     * Enqueues a registration request asynchronously.
     *
     * @param request registration request to enqueue
     * @return future completed by a consumer worker once processed
     */
    public CompletableFuture<RegistrationResult> produce(RegistrationRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        if (!acceptingRequests.get()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Registration service is shutting down and not accepting requests"));
        }

        CompletableFuture<RegistrationResult> resultFuture = new CompletableFuture<>();
        QueuedRegistrationTask task = QueuedRegistrationTask.of(request, resultFuture);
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
