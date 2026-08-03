package com.taskmanager.repository;

import com.taskmanager.exception.CorruptedFileFormatException;
import com.taskmanager.exception.InvalidTaskDataException;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.model.Task;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.Logger;

/**
 * High-performance, robust File I/O implementation of TaskRepository using Java NIO.
 * Implements atomic save swaps, auto-backup, thread safety, and corrupt file resilience.
 */
public class FileTaskRepository implements TaskRepository {
    private static final Logger LOGGER = Logger.getLogger(FileTaskRepository.class.getName());
    private static final String FILE_HEADER = "# Task Manager Storage File v1.0";
    private static final String DEFAULT_FILE_PATH = "data/tasks.txt";

    private final Path filePath;
    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();

    public FileTaskRepository() throws TaskStorageException {
        this(Paths.get(DEFAULT_FILE_PATH));
    }

    public FileTaskRepository(String customPathStr) throws TaskStorageException {
        this(Paths.get(customPathStr));
    }

    public FileTaskRepository(Path filePath) throws TaskStorageException {
        this.filePath = filePath.toAbsolutePath().normalize();
        ensureFileExists();
    }

    /**
     * Guarantees parent directories and the target file exist.
     */
    private void ensureFileExists() throws TaskStorageException {
        rwLock.writeLock().lock();
        try {
            Path parentDir = filePath.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }

            if (!Files.exists(filePath)) {
                List<String> initialLines = Arrays.asList(
                        FILE_HEADER,
                        "# Format: ID|Title|Description|Category|Priority|Status|DueDate|CreatedAt|UpdatedAt",
                        "# Do not manually alter unless adhering strictly to the pipe-delimited format."
                );
                Files.write(filePath, initialLines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                LOGGER.info("Created new storage file at: " + filePath);
            }
        } catch (IOException e) {
            throw new TaskStorageException("Failed to initialize storage file at: " + filePath, e);
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    @Override
    public List<Task> findAll() throws TaskStorageException {
        rwLock.readLock().lock();
        List<Task> tasks = new ArrayList<>();
        List<String> corruptedLinesInfo = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty() || line.trim().startsWith("#")) {
                    continue; // Skip comments and empty lines
                }
                try {
                    Task task = Task.fromFormattedString(line, lineNumber);
                    if (task != null) {
                        tasks.add(task);
                    }
                } catch (CorruptedFileFormatException e) {
                    corruptedLinesInfo.add(e.getMessage());
                    LOGGER.warning("Corrupted file entry encountered and skipped: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            throw new TaskStorageException("Error reading tasks file at " + filePath, e);
        } finally {
            rwLock.readLock().unlock();
        }

        if (!corruptedLinesInfo.isEmpty()) {
            LOGGER.warning(corruptedLinesInfo.size() + " malformed record(s) skipped during file load.");
        }

        return tasks;
    }

    @Override
    public Optional<Task> findById(int id) throws TaskStorageException {
        return findAll().stream()
                .filter(t -> t.getId() == id)
                .findFirst();
    }

    @Override
    public Task save(Task task) throws TaskStorageException, InvalidTaskDataException {
        rwLock.writeLock().lock();
        try {
            List<Task> tasks = findAll();
            int nextId = generateNextId(tasks);
            task.setId(nextId);
            task.setCreatedAt(LocalDateTime.now());
            task.setUpdatedAt(LocalDateTime.now());
            tasks.add(task);

            saveAllInternal(tasks);
            return task;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    @Override
    public Task update(Task task) throws TaskStorageException, TaskNotFoundException, InvalidTaskDataException {
        rwLock.writeLock().lock();
        try {
            List<Task> tasks = findAll();
            int index = -1;
            for (int i = 0; i < tasks.size(); i++) {
                if (tasks.get(i).getId() == task.getId()) {
                    index = i;
                    break;
                }
            }

            if (index == -1) {
                throw new TaskNotFoundException("Cannot update. Task with ID " + task.getId() + " not found.");
            }

            task.setUpdatedAt(LocalDateTime.now());
            tasks.set(index, task);
            saveAllInternal(tasks);
            return task;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteById(int id) throws TaskStorageException, TaskNotFoundException {
        rwLock.writeLock().lock();
        try {
            List<Task> tasks = findAll();
            boolean removed = tasks.removeIf(t -> t.getId() == id);
            if (!removed) {
                throw new TaskNotFoundException("Cannot delete. Task with ID " + id + " not found.");
            }
            saveAllInternal(tasks);
            return true;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    @Override
    public void saveAll(List<Task> tasks) throws TaskStorageException {
        rwLock.writeLock().lock();
        try {
            saveAllInternal(tasks);
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    /**
     * Atomically writes tasks to a temp file and replaces the main storage file safely.
     */
    private void saveAllInternal(List<Task> tasks) throws TaskStorageException {
        Path tempPath = filePath.resolveSibling(filePath.getFileName().toString() + ".tmp");

        try {
            List<String> lines = new ArrayList<>();
            lines.add(FILE_HEADER);
            lines.add("# Format: ID|Title|Description|Category|Priority|Status|DueDate|CreatedAt|UpdatedAt");
            lines.add("# Last saved: " + LocalDateTime.now());

            for (Task t : tasks) {
                lines.add(t.toFormattedString());
            }

            // Write to temporary file first
            Files.write(tempPath, lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);

            // Atomic move to overwrite actual file
            try {
                Files.move(tempPath, filePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempPath, filePath, StandardCopyOption.REPLACE_EXISTING);
            }

        } catch (IOException e) {
            // Clean up temp file if present
            try {
                Files.deleteIfExists(tempPath);
            } catch (IOException ignored) {}
            throw new TaskStorageException("Failed to persist task data atomically to file: " + filePath, e);
        }
    }

    @Override
    public void createBackup() throws TaskStorageException {
        rwLock.writeLock().lock();
        try {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path backupPath = filePath.resolveSibling(filePath.getFileName().toString() + ".bak_" + timestamp);
            Files.copy(filePath, backupPath, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("Backup successfully generated at: " + backupPath);
        } catch (IOException e) {
            throw new TaskStorageException("Failed to create file backup for " + filePath, e);
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    @Override
    public String getStoragePath() {
        return filePath.toString();
    }

    private int generateNextId(List<Task> tasks) {
        return tasks.stream()
                .mapToInt(Task::getId)
                .max()
                .orElse(0) + 1;
    }
}
