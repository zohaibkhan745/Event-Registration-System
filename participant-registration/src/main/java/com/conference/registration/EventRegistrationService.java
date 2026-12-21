package com.conference.registration;

import com.conference.records.RecordStore;
import com.conference.session.SessionManager;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * High-level facade coordinating asynchronous participant registration using a
 * Producer-Consumer {@link BlockingQueue}, an {@link ExecutorService} worker thread pool,
 * and {@link CompletableFuture} pipelines.
 */
public class EventRegistrationService implements AutoCloseable {

    private static final int DEFAULT_WORKER_THREADS = 4;
    private static final int DEFAULT_QUEUE_CAPACITY = 1024;
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 10L;

    private final SessionManager sessionManager;
    private final RecordStore recordStore;
    private final BlockingQueue<QueuedRegistrationTask> requestQueue;
    private final ExecutorService consumerPool;
    private final RegistrationProducer producer;
    private final RegistrationProcessor processor;
    private final int workerThreads;
    private final AtomicBoolean acceptingRequests = new AtomicBoolean(true);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public EventRegistrationService(SessionManager sessionManager, RecordStore recordStore) {
        this(sessionManager, recordStore, DEFAULT_WORKER_THREADS, DEFAULT_QUEUE_CAPACITY);
    }

    public EventRegistrationService(
            SessionManager sessionManager,
            RecordStore recordStore,
            int workerThreads,
            int queueCapacity) {
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager must not be null");
        this.recordStore = Objects.requireNonNull(recordStore, "recordStore must not be null");
        if (workerThreads <= 0) {
            throw new IllegalArgumentException("workerThreads must be positive");
        }
        if (queueCapacity <= 0) {
            throw new IllegalArgumentException("queueCapacity must be positive");
        }
        this.workerThreads = workerThreads;
        this.requestQueue = new LinkedBlockingQueue<>(queueCapacity);
        this.processor = new RegistrationProcessor(sessionManager, recordStore);
        this.producer = new RegistrationProducer(requestQueue, acceptingRequests);
        this.consumerPool = Executors.newFixedThreadPool(workerThreads, namedThreadFactory());
        startConsumers();
    }

    private void startConsumers() {
        for (int i = 0; i < workerThreads; i++) {
            consumerPool.submit(new RegistrationConsumer(requestQueue, processor));
        }
    }

    /**
     * Submits a participant registration request for a single session asynchronously.
     */
    public CompletableFuture<RegistrationResult> registerAsync(Participant participant, String sessionId) {
        return submitRequestAsync(new RegistrationRequest(participant, sessionId));
    }

    /**
     * Submits an explicit {@link RegistrationRequest} to the Producer-Consumer queue.
     */
    public CompletableFuture<RegistrationResult> submitRequestAsync(RegistrationRequest request) {
        return producer.produce(request);
    }

    /**
     * Submits asynchronous registration requests for a participant across multiple conference sessions
     * and aggregates all outcomes into a single {@link CompletableFuture}.
     */
    public CompletableFuture<List<RegistrationResult>> registerForMultipleSessionsAsync(
            Participant participant,
            List<String> sessionIds) {
        Objects.requireNonNull(participant, "participant must not be null");
        Objects.requireNonNull(sessionIds, "sessionIds must not be null");

        List<CompletableFuture<RegistrationResult>> futures = sessionIds.stream()
                .map(sessionId -> registerAsync(participant, sessionId))
                .collect(Collectors.toList());

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenApply(ignored -> futures.stream()
                        .map(CompletableFuture::join)
                        .collect(Collectors.toUnmodifiableList()));
    }

    /**
     * Cancels a participant's confirmed registration asynchronously and releases the session seat.
     */
    public CompletableFuture<RegistrationResult> cancelRegistrationAsync(String participantId, String sessionId) {
        throw new UnsupportedOperationException("Cancellation feature pending TDD implementation");
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public RecordStore getRecordStore() {
        return recordStore;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        acceptingRequests.set(false);
        for (int i = 0; i < workerThreads; i++) {
            try {
                requestQueue.offer(QueuedRegistrationTask.poisonPill(), SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        consumerPool.shutdown();
        try {
            if (!consumerPool.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                consumerPool.shutdownNow();
            }
        } catch (InterruptedException ex) {
            consumerPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static ThreadFactory namedThreadFactory() {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable, "registration-consumer-" + counter.getAndIncrement());
            thread.setDaemon(false);
            return thread;
        };
    }
}
