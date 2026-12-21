package com.conference.records;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Thread-safe in-memory implementation of {@link RecordStore}.
 */
public class InMemoryRecordStore implements RecordStore {

    private final ConcurrentHashMap<String, RegistrationRecord> recordsById = new ConcurrentHashMap<>();

    @Override
    public RegistrationRecord save(RegistrationRecord record) {
        Objects.requireNonNull(record, "record must not be null");
        recordsById.put(record.getRecordId(), record);
        return record;
    }

    @Override
    public Optional<RegistrationRecord> findById(String recordId) {
        if (recordId == null || recordId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(recordsById.get(recordId.trim()));
    }

    @Override
    public List<RegistrationRecord> findByParticipant(String participantId) {
        if (participantId == null || participantId.isBlank()) {
            return List.of();
        }
        String normalized = participantId.trim();
        return recordsById.values().stream()
                .filter(record -> record.getParticipantId().equals(normalized))
                .sorted(Comparator.comparing(RegistrationRecord::getRecordedAt))
                .collect(Collectors.toUnmodifiableList());
    }

    @Override
    public List<RegistrationRecord> findBySession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return List.of();
        }
        String normalized = sessionId.trim();
        return recordsById.values().stream()
                .filter(record -> record.getSessionId().equals(normalized))
                .sorted(Comparator.comparing(RegistrationRecord::getRecordedAt))
                .collect(Collectors.toUnmodifiableList());
    }

    @Override
    public List<RegistrationRecord> findConfirmedBySession(String sessionId) {
        return findBySession(sessionId).stream()
                .filter(record -> record.getStatus() == RegistrationStatus.CONFIRMED)
                .collect(Collectors.toUnmodifiableList());
    }

    @Override
    public Optional<RegistrationRecord> findConfirmedRegistration(String participantId, String sessionId) {
        if (participantId == null || sessionId == null) {
            return Optional.empty();
        }
        String pId = participantId.trim();
        String sId = sessionId.trim();
        return recordsById.values().stream()
                .filter(record -> record.getParticipantId().equals(pId)
                        && record.getSessionId().equals(sId)
                        && record.getStatus() == RegistrationStatus.CONFIRMED)
                .findFirst();
    }

    @Override
    public boolean hasConfirmedRegistration(String participantId, String sessionId) {
        return findConfirmedRegistration(participantId, sessionId).isPresent();
    }

    @Override
    public List<RegistrationRecord> findAll() {
        return recordsById.values().stream()
                .sorted(Comparator.comparing(RegistrationRecord::getRecordedAt))
                .collect(Collectors.toUnmodifiableList());
    }

    @Override
    public Map<RegistrationStatus, Long> summarizeByStatus() {
        Map<RegistrationStatus, Long> summary = new EnumMap<>(RegistrationStatus.class);
        for (RegistrationStatus status : RegistrationStatus.values()) {
            summary.put(status, 0L);
        }
        for (RegistrationRecord record : recordsById.values()) {
            summary.merge(record.getStatus(), 1L, Long::sum);
        }
        return Map.copyOf(summary);
    }
}
