package com.taskmanager.exception;

/**
 * Exception thrown when reading a line from the persistent file that fails formatting rules.
 */
public class CorruptedFileFormatException extends Exception {
    private final int lineNumber;

    public CorruptedFileFormatException(String message, int lineNumber) {
        super("Line " + lineNumber + ": " + message);
        this.lineNumber = lineNumber;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}
