package com.conference.records;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Contract for persisting and querying registration records.
 */
public interface RecordStore {

    /**
     * Saves or updates a registration record.
     */
    RegistrationRecord save(RegistrationRecord record);

    /**
     * Looks up a record by unique record ID.
     */
    Optional<RegistrationRecord> findById(String recordId);

    /**
     * Finds all records associated with a participant.
     */
    List<RegistrationRecord> findByParticipant(String participantId);

    /**
     * Finds all records associated with a session.
     */
    List<RegistrationRecord> findBySession(String sessionId);

    /**
     * Finds all currently confirmed records for a session.
     */
    List<RegistrationRecord> findConfirmedBySession(String sessionId);

    /**
     * Finds an active confirmed registration for a given participant and session, if any.
     */
    Optional<RegistrationRecord> findConfirmedRegistration(String participantId, String sessionId);

    /**
     * Returns true if the participant currently holds a confirmed seat in the session.
     */
    boolean hasConfirmedRegistration(String participantId, String sessionId);

    /**
     * Returns an immutable snapshot of all stored records.
     */
    List<RegistrationRecord> findAll();

    /**
     * Produces an aggregated count of records grouped by status.
     */
    Map<RegistrationStatus, Long> summarizeByStatus();
}
