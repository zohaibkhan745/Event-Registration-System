package com.conference.session;

/**
 * Thrown when attempting to create a session with an already registered ID.
 */
public class DuplicateSessionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateSessionException(String message) {
        super(message);
    }
}
