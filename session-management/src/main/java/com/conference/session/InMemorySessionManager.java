package com.conference.session;

import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory implementation of {@link SessionManager}.
 */
public class InMemorySessionManager implements SessionManager {

    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    @Override
    public Session createSession(Session session) {
        Objects.requireNonNull(session, "session must not be null");
        Session existing = sessions.putIfAbsent(session.getSessionId(), session);
        if (existing != null) {
            throw new DuplicateSessionException("Session already exists: " + session.getSessionId());
        }
        return session;
    }

    @Override
    public Optional<Session> findSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(sessions.get(sessionId.trim()));
    }

    @Override
    public Collection<Session> getAllSessions() {
        return Collections.unmodifiableCollection(sessions.values());
    }

    @Override
    public boolean tryAcquireSeat(String sessionId) {
        Session session = requireSession(sessionId);
        return session.tryReserveSeat();
    }

    @Override
    public boolean releaseSeat(String sessionId) {
        Session session = requireSession(sessionId);
        return session.releaseSeat();
    }

    private Session requireSession(String sessionId) {
        return findSession(sessionId)
                .orElseThrow(() -> new SessionNotFoundException("Session not found: " + sessionId));
    }
}
