package com.taskmanager.exception;

/**
 * Exception thrown when input data for a task is invalid.
 */
public class InvalidTaskDataException extends Exception {
    public InvalidTaskDataException(String message) {
        super(message);
    }
}
