package com.conference.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemorySessionManagerTest {

    private InMemorySessionManager sessionManager;

    @BeforeEach
    void setUp() {
        sessionManager = new InMemorySessionManager();
    }

    @Test
    void shouldCreateFindAndListSessions() {
        Session s1 = new Session("S1", "Cloud Architecture", "Alice", 5, LocalDateTime.now());
        sessionManager.createSession(s1);

        assertTrue(sessionManager.findSession("S1").isPresent());
        assertFalse(sessionManager.findSession("UNKNOWN").isPresent());
        assertFalse(sessionManager.findSession("  ").isPresent());
        assertEquals(1, sessionManager.getAllSessions().size());
    }

    @Test
    void shouldRejectDuplicateSessionId() {
        Session s1 = new Session("S1", "Cloud Architecture", "Alice", 5, LocalDateTime.now());
        Session dup = new Session("S1", "Other Title", "Bob", 10, LocalDateTime.now());
        sessionManager.createSession(s1);

        assertThrows(DuplicateSessionException.class, () -> sessionManager.createSession(dup));
    }

    @Test
    void shouldThrowSessionNotFoundWhenAcquiringOrReleasingUnknownSession() {
        assertThrows(SessionNotFoundException.class, () -> sessionManager.tryAcquireSeat("NOPE"));
        assertThrows(SessionNotFoundException.class, () -> sessionManager.releaseSeat("NOPE"));
    }

    @Test
    void shouldAcquireAndReleaseThroughManager() {
        sessionManager.createSession(new Session("S1", "Cloud Architecture", "Alice", 1, LocalDateTime.now()));

        assertTrue(sessionManager.tryAcquireSeat("S1"));
        assertFalse(sessionManager.tryAcquireSeat("S1"));
        assertTrue(sessionManager.releaseSeat("S1"));
        assertTrue(sessionManager.tryAcquireSeat("S1"));
    }
}
