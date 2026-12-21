package com.conference.registration;

import com.conference.records.InMemoryRecordStore;
import com.conference.records.RecordStore;
import com.conference.records.RegistrationStatus;
import com.conference.session.InMemorySessionManager;
import com.conference.session.Session;
import com.conference.session.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventRegistrationServiceTest {

    private SessionManager sessionManager;
    private RecordStore recordStore;
    private EventRegistrationService registrationService;

    @BeforeEach
    void setUp() {
        sessionManager = new InMemorySessionManager();
        recordStore = new InMemoryRecordStore();
        LocalDateTime start = LocalDateTime.of(2026, 12, 22, 10, 0);

        sessionManager.createSession(new Session("S-JAVA", "Modern Java Concurrency", "Dr. Heinz", 5, start));
        sessionManager.createSession(new Session("S-CLOUD", "Kubernetes Deep Dive", "Dr. Kelsey", 3, start.plusHours(2)));
        sessionManager.createSession(new Session("S-AI", "Applied LLMs", "Dr. Fei", 2, start.plusHours(4)));

        registrationService = new EventRegistrationService(sessionManager, recordStore, 4, 512);
    }

    @AfterEach
    void tearDown() {
        registrationService.close();
    }

    @Test
    @Timeout(10)
    void shouldConfirmValidSingleAndMultiSessionRegistrations() {
        Participant participant = new Participant("P-100", "Zohaib Khan", "zohaib@university.edu");

        List<RegistrationResult> results = registrationService
                .registerForMultipleSessionsAsync(participant, List.of("S-JAVA", "S-CLOUD", "S-AI"))
                .join();

        assertEquals(3, results.size());
        assertTrue(results.stream().allMatch(RegistrationResult::isConfirmed));
        assertEquals(3, recordStore.findByParticipant("P-100").size());
        assertEquals(1, sessionManager.findSession("S-JAVA").orElseThrow().getReservedCount());
        assertEquals(1, sessionManager.findSession("S-CLOUD").orElseThrow().getReservedCount());
        assertEquals(1, sessionManager.findSession("S-AI").orElseThrow().getReservedCount());
    }

    @Test
    @Timeout(10)
    void shouldRejectDuplicateRegistrationsSequentiallyAndConcurrently() throws Exception {
        Participant participant = new Participant("P-DUP", "Ayesha Tariq", "ayesha@university.edu");

        int attempts = 12;
        ExecutorService callers = Executors.newFixedThreadPool(attempts);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<CompletableFuture<RegistrationResult>>> submitted = new ArrayList<>();

        try {
            for (int i = 0; i < attempts; i++) {
                submitted.add(callers.submit(() -> {
                    startGate.await();
                    return registrationService.registerAsync(participant, "S-JAVA");
                }));
            }
            startGate.countDown();

            List<RegistrationResult> outcomes = new ArrayList<>();
            for (Future<CompletableFuture<RegistrationResult>> future : submitted) {
                outcomes.add(future.get().join());
            }

            long confirmedCount = outcomes.stream()
                    .filter(r -> r.getStatus() == RegistrationStatus.CONFIRMED)
                    .count();
            long duplicateCount = outcomes.stream()
                    .filter(r -> r.getStatus() == RegistrationStatus.REJECTED_DUPLICATE)
                    .count();

            assertEquals(1L, confirmedCount, "Exactly one seat should be confirmed");
            assertEquals(attempts - 1L, duplicateCount, "All other attempts must be flagged as duplicates");
            assertEquals(1, sessionManager.findSession("S-JAVA").orElseThrow().getReservedCount(),
                    "Duplicate attempts must not consume extra session capacity");
        } finally {
            callers.shutdownNow();
        }
    }

    @Test
    @Timeout(10)
    void shouldStrictlyEnforceSessionCapacityLimitUnderConcurrentLoad() throws Exception {
        int totalParticipants = 50;
        int sessionCapacity = 5; // S-JAVA capacity is 5
        ExecutorService producerPool = Executors.newFixedThreadPool(16);
        List<CompletableFuture<RegistrationResult>> futures = new ArrayList<>();

        try {
            List<Future<CompletableFuture<RegistrationResult>>> callerTasks = new ArrayList<>();
            for (int i = 1; i <= totalParticipants; i++) {
                final int idx = i;
                callerTasks.add(producerPool.submit(() -> {
                    Participant p = new Participant("P-" + idx, "User " + idx, "user" + idx + "@uni.edu");
                    return registrationService.registerAsync(p, "S-JAVA");
                }));
            }
            for (Future<CompletableFuture<RegistrationResult>> task : callerTasks) {
                futures.add(task.get());
            }
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } finally {
            producerPool.shutdownNow();
        }

        Map<RegistrationStatus, Long> summary = recordStore.summarizeByStatus();
        assertEquals(sessionCapacity, summary.get(RegistrationStatus.CONFIRMED));
        assertEquals(totalParticipants - sessionCapacity, summary.get(RegistrationStatus.REJECTED_SESSION_FULL));

        Session javaSession = sessionManager.findSession("S-JAVA").orElseThrow();
        assertTrue(javaSession.isFull());
        assertEquals(sessionCapacity, javaSession.getReservedCount());
        assertEquals(0, javaSession.getAvailableSeats());
    }

    @Test
    @Timeout(10)
    void shouldRejectInvalidSessionIdGracefully() {
        Participant participant = new Participant("P-404", "Bilal Ahmed", "bilal@uni.edu");
        RegistrationResult result = registrationService.registerAsync(participant, "NON-EXISTENT").join();

        assertFalse(result.isConfirmed());
        assertEquals(RegistrationStatus.REJECTED_INVALID_SESSION, result.getStatus());
        assertEquals(1, recordStore.findByParticipant("P-404").size());
    }
}
