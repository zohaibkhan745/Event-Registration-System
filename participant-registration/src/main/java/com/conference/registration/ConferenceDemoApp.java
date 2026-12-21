package com.conference.registration;

import com.conference.records.InMemoryRecordStore;
import com.conference.records.RecordStore;
import com.conference.records.RegistrationStatus;
import com.conference.session.InMemorySessionManager;
import com.conference.session.Session;
import com.conference.session.SessionManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Demonstration of concurrent conference registration processing using Producer-Consumer queues,
 * {@link ExecutorService} thread pools, {@link CompletableFuture}, and {@link java.util.concurrent.Semaphore}-guarded
 * session capacities.
 */
public final class ConferenceDemoApp {

    private ConferenceDemoApp() {
    }

    public static void main(String[] args) throws Exception {
        SessionManager sessionManager = new InMemorySessionManager();
        RecordStore recordStore = new InMemoryRecordStore();

        LocalDateTime conferenceDay = LocalDateTime.of(2026, 12, 22, 9, 0);
        sessionManager.createSession(new Session("SES-AI", "Generative AI Systems", "Dr. Sarah Chen", 5, conferenceDay));
        sessionManager.createSession(new Session("SES-CLOUD", "Cloud-Native Microservices", "Prof. Bilal Khan", 4, conferenceDay.plusHours(2)));
        sessionManager.createSession(new Session("SES-SEC", "Zero-Trust DevSecOps", "Engr. Ayesha Noor", 3, conferenceDay.plusHours(4)));

        System.out.println("==================================================================");
        System.out.println("   UNIVERSITY TECHNICAL CONFERENCE - CONCURRENT REGISTRATION DEMO ");
        System.out.println("==================================================================");

        ExecutorService producerPool = Executors.newFixedThreadPool(8);
        List<CompletableFuture<RegistrationResult>> asyncResults = new ArrayList<>();

        try (EventRegistrationService registrationService =
                     new EventRegistrationService(sessionManager, recordStore, 4, 256)) {

            List<Future<List<CompletableFuture<RegistrationResult>>>> submissions = new ArrayList<>();

            // 15 concurrent participants each registering across multiple sessions (plus a duplicate request)
            for (int i = 1; i <= 15; i++) {
                final int id = i;
                submissions.add(producerPool.submit(() -> {
                    Participant participant = new Participant(
                            String.format("P-%03d", id),
                            "Participant " + id,
                            "participant" + id + "@university.edu");

                    List<CompletableFuture<RegistrationResult>> futures = new ArrayList<>();
                    futures.add(registrationService.registerAsync(participant, "SES-AI"));
                    futures.add(registrationService.registerAsync(participant, "SES-CLOUD"));
                    if (id <= 6) {
                        futures.add(registrationService.registerAsync(participant, "SES-SEC"));
                    }
                    if (id <= 3) {
                        // Intentional duplicate submission to demonstrate duplicate prevention
                        futures.add(registrationService.registerAsync(participant, "SES-AI"));
                    }
                    return futures;
                }));
            }

            for (Future<List<CompletableFuture<RegistrationResult>>> submission : submissions) {
                asyncResults.addAll(submission.get());
            }

            CompletableFuture.allOf(asyncResults.toArray(new CompletableFuture[0])).join();
        } finally {
            producerPool.shutdownNow();
        }

        System.out.println("\n--- Session Capacity Status After Concurrent Burst ---");
        for (Session session : sessionManager.getAllSessions()) {
            System.out.printf("  %-10s | %-28s | Reserved: %d/%d | Available: %d%n",
                    session.getSessionId(),
                    session.getTitle(),
                    session.getReservedCount(),
                    session.getCapacity(),
                    session.getAvailableSeats());
        }

        Map<RegistrationStatus, Long> summary = recordStore.summarizeByStatus();
        System.out.println("\n--- Registration Records Summary ---");
        System.out.printf("  Total Requests Processed : %d%n", recordStore.findAll().size());
        for (Map.Entry<RegistrationStatus, Long> entry : summary.entrySet()) {
            System.out.printf("  %-25s: %d%n", entry.getKey(), entry.getValue());
        }
        System.out.println("==================================================================");
    }
}
