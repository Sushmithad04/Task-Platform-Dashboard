package com.taskmanager.exception;

/**
 * Exception thrown when file storage operations fail.
 */
public class TaskStorageException extends Exception {
    public TaskStorageException(String message) {
        super(message);
    }

    public TaskStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
