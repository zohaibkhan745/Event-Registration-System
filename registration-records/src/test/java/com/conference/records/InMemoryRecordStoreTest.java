package com.conference.records;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRecordStoreTest {

    private InMemoryRecordStore recordStore;

    @BeforeEach
    void setUp() {
        recordStore = new InMemoryRecordStore();
    }

    @Test
    void shouldValidateRecordFields() {
        Instant now = Instant.now();
        assertThrows(IllegalArgumentException.class, () -> new RegistrationRecord(
                " ", "P1", "Ali", "ali@uni.edu", "S1", RegistrationStatus.CONFIRMED, "ok", now));
        assertThrows(NullPointerException.class, () -> new RegistrationRecord(
                "R1", "P1", "Ali", "ali@uni.edu", "S1", null, "ok", now));
    }

    @Test
    void shouldSaveQueryAndSummarizeRecords() {
        Instant t1 = Instant.parse("2026-12-21T04:00:00Z");
        Instant t2 = Instant.parse("2026-12-21T04:01:00Z");

        RegistrationRecord r1 = new RegistrationRecord(
                "REC-1", "P1", "Zohaib", "zohaib@uni.edu", "S1",
                RegistrationStatus.CONFIRMED, "Seat confirmed", t1);
        RegistrationRecord r2 = new RegistrationRecord(
                "REC-2", "P2", "Ayesha", "ayesha@uni.edu", "S1",
                RegistrationStatus.REJECTED_SESSION_FULL, "Session full", t2);

        recordStore.save(r1);
        recordStore.save(r2);

        assertTrue(recordStore.findById("REC-1").isPresent());
        assertTrue(recordStore.hasConfirmedRegistration("P1", "S1"));
        assertFalse(recordStore.hasConfirmedRegistration("P2", "S1"));
        assertEquals(2, recordStore.findBySession("S1").size());
        assertEquals(1, recordStore.findConfirmedBySession("S1").size());
        assertEquals(1, recordStore.findByParticipant("P1").size());

        Map<RegistrationStatus, Long> summary = recordStore.summarizeByStatus();
        assertEquals(1L, summary.get(RegistrationStatus.CONFIRMED));
        assertEquals(1L, summary.get(RegistrationStatus.REJECTED_SESSION_FULL));
        assertEquals(0L, summary.get(RegistrationStatus.CANCELLED));
    }

    @Test
    void shouldSupportImmutableStatusTransition() {
        Instant now = Instant.now();
        RegistrationRecord confirmed = new RegistrationRecord(
                "REC-1", "P1", "Zohaib", "zohaib@uni.edu", "S1",
                RegistrationStatus.CONFIRMED, "Confirmed", now);
        recordStore.save(confirmed);

        RegistrationRecord cancelled = confirmed.withStatus(
                RegistrationStatus.CANCELLED, "Cancelled by participant", now.plusSeconds(30));
        recordStore.save(cancelled);

        assertFalse(recordStore.hasConfirmedRegistration("P1", "S1"));
        assertEquals(RegistrationStatus.CANCELLED, recordStore.findById("REC-1").orElseThrow().getStatus());
    }

    @Test
    @Timeout(10)
    void shouldPersistConcurrentRecordsSafely() throws Exception {
        int totalRecords = 80;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < totalRecords; i++) {
                int idx = i;
                futures.add(pool.submit(() -> recordStore.save(new RegistrationRecord(
                        "REC-" + idx,
                        "P-" + idx,
                        "Participant " + idx,
                        "p" + idx + "@uni.edu",
                        "S-" + (idx % 4),
                        RegistrationStatus.CONFIRMED,
                        "Confirmed",
                        Instant.now()))));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(totalRecords, recordStore.findAll().size());
    }
}
