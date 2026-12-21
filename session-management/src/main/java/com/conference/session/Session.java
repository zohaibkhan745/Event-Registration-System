package com.conference.session;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Represents a conference session with thread-safe capacity management.
 * Seat capacity is guarded by a fair {@link Semaphore} paired with a {@link ReentrantLock}
 * so concurrent reservations never exceed capacity and seat releases remain bounded.
 */
public final class Session {

    private final String sessionId;
    private final String title;
    private final String speaker;
    private final int capacity;
    private final LocalDateTime startTime;
    private final Semaphore seatPermits;
    private final ReentrantLock stateLock;
    private int reservedCount;

    /**
     * Creates a new conference session.
     *
     * @param sessionId unique session identifier
     * @param title     session title
     * @param speaker   presenter name
     * @param capacity  maximum seat capacity (must be positive)
     * @param startTime scheduled session start time
     */
    public Session(String sessionId, String title, String speaker, int capacity, LocalDateTime startTime) {
        this.sessionId = requireNonBlank(sessionId, "sessionId");
        this.title = requireNonBlank(title, "title");
        this.speaker = requireNonBlank(speaker, "speaker");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Session capacity must be positive, got: " + capacity);
        }
        this.capacity = capacity;
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.seatPermits = new Semaphore(capacity, true);
        this.stateLock = new ReentrantLock(true);
        this.reservedCount = 0;
    }

    /**
     * Attempts to reserve one seat in this session without blocking.
     *
     * @return {@code true} if a seat permit was acquired; {@code false} if the session is full
     */
    public boolean tryReserveSeat() {
        stateLock.lock();
        try {
            if (seatPermits.tryAcquire()) {
                reservedCount++;
                return true;
            }
            return false;
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Releases one previously reserved seat back into the session pool.
     *
     * @return {@code true} if a seat was released; {@code false} if no seats were reserved
     */
    public boolean releaseSeat() {
        stateLock.lock();
        try {
            if (reservedCount <= 0) {
                return false;
            }
            reservedCount--;
            seatPermits.release();
            return true;
        } finally {
            stateLock.unlock();
        }
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getTitle() {
        return title;
    }

    public String getSpeaker() {
        return speaker;
    }

    public int getCapacity() {
        return capacity;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * Returns the current number of reserved seats.
     */
    public int getReservedCount() {
        stateLock.lock();
        try {
            return reservedCount;
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Returns the remaining available seats in this session.
     */
    public int getAvailableSeats() {
        stateLock.lock();
        try {
            return seatPermits.availablePermits();
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Returns {@code true} when all seats in this session are occupied.
     */
    public boolean isFull() {
        return getAvailableSeats() == 0;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return String.format("Session[id=%s, title=%s, reserved=%d/%d]",
                sessionId, title, getReservedCount(), capacity);
    }
}
