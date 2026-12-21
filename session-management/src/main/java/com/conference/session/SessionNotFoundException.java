package com.conference.session;

/**
 * Thrown when an operation references a session ID that does not exist.
 */
public class SessionNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SessionNotFoundException(String message) {
        super(message);
    }
}
