package com.conference.session;

import java.util.Collection;
import java.util.Optional;

/**
 * Contract for managing conference sessions and seat capacity.
 * Decouples session lifecycle and capacity enforcement from registration orchestration.
 */
public interface SessionManager {

    /**
     * Registers a new conference session.
     *
     * @param session session to register
     * @return the registered session
     * @throws DuplicateSessionException if a session with the same ID already exists
     */
    Session createSession(Session session);

    /**
     * Looks up a session by ID.
     *
     * @param sessionId session identifier
     * @return matching session if present
     */
    Optional<Session> findSession(String sessionId);

    /**
     * Returns an unmodifiable snapshot of all registered sessions.
     */
    Collection<Session> getAllSessions();

    /**
     * Attempts to acquire one seat in the specified session.
     *
     * @param sessionId target session identifier
     * @return {@code true} if a seat was acquired, {@code false} if full
     * @throws SessionNotFoundException if the session does not exist
     */
    boolean tryAcquireSeat(String sessionId);

    /**
     * Releases one seat in the specified session.
     *
     * @param sessionId target session identifier
     * @return {@code true} if a seat was released, {@code false} if none were reserved
     * @throws SessionNotFoundException if the session does not exist
     */
    boolean releaseSeat(String sessionId);
}
