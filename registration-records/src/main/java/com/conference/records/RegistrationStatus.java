package com.conference.records;

/**
 * Outcome status of a registration request recorded in the audit log.
 */
public enum RegistrationStatus {
    CONFIRMED,
    REJECTED_SESSION_FULL,
    REJECTED_DUPLICATE,
    REJECTED_INVALID_SESSION,
    CANCELLED
}
