package com.conference.registration;

/**
 * Immutable conference participant model.
 */
public final class Participant {

    private final String participantId;
    private final String fullName;
    private final String email;

    public Participant(String participantId, String fullName, String email) {
        this.participantId = requireNonBlank(participantId, "participantId");
        this.fullName = requireNonBlank(fullName, "fullName");
        this.email = requireValidEmail(email);
    }

    public String getParticipantId() {
        return participantId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    private static String requireValidEmail(String email) {
        String cleaned = requireNonBlank(email, "email");
        int atIndex = cleaned.indexOf('@');
        if (atIndex <= 0 || atIndex == cleaned.length() - 1) {
            throw new IllegalArgumentException("Invalid email format: " + email);
        }
        return cleaned;
    }

    @Override
    public String toString() {
        return String.format("Participant[id=%s, name=%s, email=%s]", participantId, fullName, email);
    }
}
