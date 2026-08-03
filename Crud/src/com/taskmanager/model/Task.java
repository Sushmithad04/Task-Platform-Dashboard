package com.taskmanager.model;

import com.taskmanager.exception.CorruptedFileFormatException;
import com.taskmanager.exception.InvalidTaskDataException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;

/**
 * Task domain model representing a single manageable task.
 */
public class Task {
    private static final String DELIMITER = "|";
    private static final String ESCAPED_DELIMITER = "\\|";
    private static final String PIPE_REPLACEMENT = "~~PIPE~~";
    private static final String NEWLINE_REPLACEMENT = "~~NL~~";

    private int id;
    private String title;
    private String description;
    private String category;
    private Priority priority;
    private Status status;
    private LocalDate dueDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Task() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.priority = Priority.MEDIUM;
        this.status = Status.PENDING;
        this.category = "General";
    }

    public Task(int id, String title, String description, String category, Priority priority, Status status, LocalDate dueDate) throws InvalidTaskDataException {
        this();
        setId(id);
        setTitle(title);
        setDescription(description);
        setCategory(category);
        setPriority(priority);
        setStatus(status);
        setDueDate(dueDate);
    }

    public Task(int id, String title, String description, String category, Priority priority, Status status, LocalDate dueDate, LocalDateTime createdAt, LocalDateTime updatedAt) throws InvalidTaskDataException {
        this(id, title, description, category, priority, status, dueDate);
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
        this.updatedAt = updatedAt != null ? updatedAt : LocalDateTime.now();
    }

    // Getters and Setters with Validation
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) throws InvalidTaskDataException {
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidTaskDataException("Task title cannot be null or empty.");
        }
        this.title = title.trim();
        this.updatedAt = LocalDateTime.now();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description != null ? description.trim() : "";
        this.updatedAt = LocalDateTime.now();
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = (category != null && !category.trim().isEmpty()) ? category.trim() : "General";
        this.updatedAt = LocalDateTime.now();
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority != null ? priority : Priority.MEDIUM;
        this.updatedAt = LocalDateTime.now();
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status != null ? status : Status.PENDING;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * Converts Task object into a text file record line.
     * Format: id|title|description|category|priority|status|dueDate|createdAt|updatedAt
     */
    public String toFormattedString() {
        String safeTitle = sanitizeForFile(title);
        String safeDesc = sanitizeForFile(description);
        String safeCategory = sanitizeForFile(category);
        String dueStr = (dueDate != null) ? dueDate.toString() : "NONE";
        String createdStr = (createdAt != null) ? createdAt.toString() : LocalDateTime.now().toString();
        String updatedStr = (updatedAt != null) ? updatedAt.toString() : LocalDateTime.now().toString();

        return String.join(DELIMITER,
                String.valueOf(id),
                safeTitle,
                safeDesc,
                safeCategory,
                priority.name(),
                status.name(),
                dueStr,
                createdStr,
                updatedStr
        );
    }

    /**
     * Parses a text line from file storage into a Task instance.
     */
    public static Task fromFormattedString(String line, int lineNumber) throws CorruptedFileFormatException {
        if (line == null || line.trim().isEmpty() || line.trim().startsWith("#")) {
            return null; // Ignore comments or blank lines
        }

        String[] parts = line.split(ESCAPED_DELIMITER, -1);
        if (parts.length < 9) {
            throw new CorruptedFileFormatException("Expected 9 fields separated by '|', but found " + parts.length + " in record: " + line, lineNumber);
        }

        try {
            int id = Integer.parseInt(parts[0].trim());
            String title = desanitizeFromFile(parts[1]);
            String description = desanitizeFromFile(parts[2]);
            String category = desanitizeFromFile(parts[3]);
            Priority priority = Priority.fromString(parts[4]);
            Status status = Status.fromString(parts[5]);

            LocalDate dueDate = "NONE".equalsIgnoreCase(parts[6].trim()) || parts[6].trim().isEmpty()
                    ? null
                    : LocalDate.parse(parts[6].trim());

            LocalDateTime createdAt = parseDateTimeOrDefault(parts[7].trim());
            LocalDateTime updatedAt = parseDateTimeOrDefault(parts[8].trim());

            return new Task(id, title, description, category, priority, status, dueDate, createdAt, updatedAt);

        } catch (NumberFormatException e) {
            throw new CorruptedFileFormatException("Invalid Task ID number: " + parts[0], lineNumber);
        } catch (DateTimeParseException e) {
            throw new CorruptedFileFormatException("Invalid date format: " + e.getMessage(), lineNumber);
        } catch (InvalidTaskDataException e) {
            throw new CorruptedFileFormatException("Invalid task attributes: " + e.getMessage(), lineNumber);
        }
    }

    private static String sanitizeForFile(String input) {
        if (input == null) return "";
        return input.replace("|", PIPE_REPLACEMENT)
                    .replace("\r\n", NEWLINE_REPLACEMENT)
                    .replace("\n", NEWLINE_REPLACEMENT);
    }

    private static String desanitizeFromFile(String input) {
        if (input == null) return "";
        return input.replace(PIPE_REPLACEMENT, "|")
                    .replace(NEWLINE_REPLACEMENT, "\n");
    }

    private static LocalDateTime parseDateTimeOrDefault(String text) {
        if (text == null || text.trim().isEmpty()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(text.trim());
        } catch (DateTimeParseException e) {
            return LocalDateTime.now();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Task task = (Task) o;
        return id == task.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("[%d] %s (%s | %s) - Priority: %s, Due: %s",
                id, title, category, status, priority, dueDate != null ? dueDate : "No Due Date");
    }
}
