package com.conference.registration;

import java.util.Objects;
import java.util.concurrent.BlockingQueue;

/**
 * Consumer worker in the Producer-Consumer pipeline.
 * Pulls {@link QueuedRegistrationTask} items from the shared {@link BlockingQueue},
 * delegates business execution to {@link RegistrationProcessor}, and completes each
 * request's {@link java.util.concurrent.CompletableFuture}.
 */
public class RegistrationConsumer implements Runnable {

    private final BlockingQueue<QueuedRegistrationTask> queue;
    private final RegistrationProcessor processor;

    public RegistrationConsumer(BlockingQueue<QueuedRegistrationTask> queue, RegistrationProcessor processor) {
        this.queue = Objects.requireNonNull(queue, "queue must not be null");
        this.processor = Objects.requireNonNull(processor, "processor must not be null");
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                QueuedRegistrationTask task = queue.take();
                if (task.isPoisonPill()) {
                    break;
                }
                processTask(task);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void processTask(QueuedRegistrationTask task) {
        try {
            RegistrationResult result = processor.process(task.getRequest());
            task.getResultFuture().complete(result);
        } catch (RuntimeException ex) {
            task.getResultFuture().completeExceptionally(ex);
        }
    }
}
