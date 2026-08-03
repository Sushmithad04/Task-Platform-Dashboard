package com.taskmanager.model;

/**
 * Status states for tasks.
 */
public enum Status {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    ARCHIVED;

    public static Status fromString(String text) {
        if (text == null || text.trim().isEmpty()) {
            return PENDING;
        }
        try {
            return Status.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return PENDING;
        }
    }
}
