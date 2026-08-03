package com.taskmanager.model;

/**
 * Priority levels for tasks.
 */
public enum Priority {
    LOW,
    MEDIUM,
    HIGH,
    URGENT;

    public static Priority fromString(String text) {
        if (text == null || text.trim().isEmpty()) {
            return MEDIUM;
        }
        try {
            return Priority.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return MEDIUM;
        }
    }
}
