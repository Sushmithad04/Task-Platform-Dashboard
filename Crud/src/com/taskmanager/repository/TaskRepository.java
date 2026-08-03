package com.taskmanager.repository;

import com.taskmanager.exception.InvalidTaskDataException;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.model.Task;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for Task CRUD data persistence operations.
 */
public interface TaskRepository {

    /**
     * Retrieves all stored tasks.
     * @return List of all tasks.
     */
    List<Task> findAll() throws TaskStorageException;

    /**
     * Finds a single task by its unique ID.
     * @param id The ID to search.
     * @return Optional containing the Task if found.
     */
    Optional<Task> findById(int id) throws TaskStorageException;

    /**
     * Saves a new task into persistent storage.
     * @param task The task to insert.
     * @return The saved task with an assigned ID.
     */
    Task save(Task task) throws TaskStorageException, InvalidTaskDataException;

    /**
     * Updates an existing task in persistent storage.
     * @param task The task to update.
     * @return The updated task.
     */
    Task update(Task task) throws TaskStorageException, TaskNotFoundException, InvalidTaskDataException;

    /**
     * Deletes a task by ID.
     * @param id ID of the task to delete.
     * @return true if deleted successfully.
     */
    boolean deleteById(int id) throws TaskStorageException, TaskNotFoundException;

    /**
     * Replaces the persistent file contents with a given list of tasks.
     * @param tasks List of tasks to write.
     */
    void saveAll(List<Task> tasks) throws TaskStorageException;

    /**
     * Creates a timestamped backup copy of the current text file storage.
     */
    void createBackup() throws TaskStorageException;

    /**
     * Returns the absolute path of the persistent file being used.
     */
    String getStoragePath();
}
