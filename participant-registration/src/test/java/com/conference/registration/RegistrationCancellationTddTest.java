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
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TDD test suite developed via Red-Green-Refactor for asynchronous registration
 * cancellation and session seat capacity reclamation.
 */
class RegistrationCancellationTddTest {

    private SessionManager sessionManager;
    private RecordStore recordStore;
    private EventRegistrationService registrationService;

    @BeforeEach
    void setUp() {
        sessionManager = new InMemorySessionManager();
        recordStore = new InMemoryRecordStore();
        sessionManager.createSession(
                new Session("S-LIMITED", "Workshop: Clean Architecture", "Dr. Uncle Bob", 1,
                        LocalDateTime.of(2026, 12, 22, 14, 0)));
        registrationService = new EventRegistrationService(sessionManager, recordStore, 2, 64);
    }

    @AfterEach
    void tearDown() {
        registrationService.close();
    }

    @Test
    @Timeout(10)
    void shouldCancelConfirmedRegistrationAndReclaimSessionCapacity() {
        Participant p1 = new Participant("P-1", "Zohaib", "zohaib@uni.edu");
        Participant p2 = new Participant("P-2", "Hamza", "hamza@uni.edu");

        RegistrationResult firstBooking = registrationService.registerAsync(p1, "S-LIMITED").join();
        assertTrue(firstBooking.isConfirmed());

        RegistrationResult rejectedWhenFull = registrationService.registerAsync(p2, "S-LIMITED").join();
        assertEquals(RegistrationStatus.REJECTED_SESSION_FULL, rejectedWhenFull.getStatus());

        RegistrationResult cancellation = registrationService.cancelRegistrationAsync("P-1", "S-LIMITED").join();
        assertEquals(RegistrationStatus.CANCELLED, cancellation.getStatus());
        assertFalse(recordStore.hasConfirmedRegistration("P-1", "S-LIMITED"));
        assertEquals(1, sessionManager.findSession("S-LIMITED").orElseThrow().getAvailableSeats());

        RegistrationResult secondBooking = registrationService.registerAsync(p2, "S-LIMITED").join();
        assertTrue(secondBooking.isConfirmed());
    }

    @Test
    @Timeout(10)
    void shouldAllowSameParticipantToReRegisterAfterCancelling() {
        Participant p1 = new Participant("P-1", "Zohaib", "zohaib@uni.edu");

        assertTrue(registrationService.registerAsync(p1, "S-LIMITED").join().isConfirmed());
        assertEquals(RegistrationStatus.CANCELLED,
                registrationService.cancelRegistrationAsync("P-1", "S-LIMITED").join().getStatus());

        RegistrationResult rebooked = registrationService.registerAsync(p1, "S-LIMITED").join();
        assertTrue(rebooked.isConfirmed(), "Cancelled participant should not be rejected as duplicate");
    }

    @Test
    @Timeout(10)
    void shouldCompleteExceptionallyWhenCancellingNonExistentRegistration() {
        CompletionException thrown = assertThrows(CompletionException.class,
                () -> registrationService.cancelRegistrationAsync("P-UNKNOWN", "S-LIMITED").join());
        assertTrue(thrown.getCause() instanceof IllegalStateException);
    }
}
