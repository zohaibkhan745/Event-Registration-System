package com.conference.session;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionTest {

    @Test
    void shouldRejectInvalidConstructorArguments() {
        LocalDateTime now = LocalDateTime.now();
        assertThrows(IllegalArgumentException.class, () -> new Session(" ", "Title", "Speaker", 10, now));
        assertThrows(IllegalArgumentException.class, () -> new Session("S1", "", "Speaker", 10, now));
        assertThrows(IllegalArgumentException.class, () -> new Session("S1", "Title", null, 10, now));
        assertThrows(IllegalArgumentException.class, () -> new Session("S1", "Title", "Speaker", 0, now));
        assertThrows(IllegalArgumentException.class, () -> new Session("S1", "Title", "Speaker", -5, now));
        assertThrows(NullPointerException.class, () -> new Session("S1", "Title", "Speaker", 5, null));
    }

    @Test
    void shouldEnforceCapacityAndAllowBoundedSeatRelease() {
        Session session = new Session("S-101", "Distributed Java", "Dr. Ada", 2, LocalDateTime.now());

        assertEquals(2, session.getAvailableSeats());
        assertFalse(session.isFull());
        assertFalse(session.releaseSeat(), "Cannot release before any seat is reserved");

        assertTrue(session.tryReserveSeat());
        assertTrue(session.tryReserveSeat());
        assertFalse(session.tryReserveSeat(), "Third reservation must fail at capacity");
        assertTrue(session.isFull());
        assertEquals(2, session.getReservedCount());
        assertEquals(0, session.getAvailableSeats());

        assertTrue(session.releaseSeat());
        assertFalse(session.isFull());
        assertEquals(1, session.getReservedCount());
        assertEquals(1, session.getAvailableSeats());
        assertTrue(session.tryReserveSeat());
    }

    @Test
    void shouldNeverExceedCapacityUnderHighConcurrency() throws Exception {
        int capacity = 10;
        int contenders = 64;
        Session session = new Session("S-CONC", "Concurrency Lab", "Prof. Lea", capacity, LocalDateTime.now());

        ExecutorService pool = Executors.newFixedThreadPool(contenders);
        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < contenders; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    if (session.tryReserveSeat()) {
                        successes.incrementAndGet();
                    }
                    return null;
                }));
            }
            ready.await();
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(capacity, successes.get());
        assertEquals(capacity, session.getReservedCount());
        assertEquals(0, session.getAvailableSeats());
        assertTrue(session.isFull());
    }
}
