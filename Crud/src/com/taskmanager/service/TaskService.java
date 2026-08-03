package com.taskmanager.service;

import com.taskmanager.exception.InvalidTaskDataException;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.repository.TaskRepository;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Business Logic Service for task management, search, filtering, and stats calculations.
 */
public class TaskService {
    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    public List<Task> getAllTasks() throws TaskStorageException {
        return repository.findAll();
    }

    public Optional<Task> getTaskById(int id) throws TaskStorageException {
        return repository.findById(id);
    }

    public Task createTask(String title, String description, String category, Priority priority, LocalDate dueDate) throws TaskStorageException, InvalidTaskDataException {
        Task task = new Task(0, title, description, category, priority, Status.PENDING, dueDate);
        return repository.save(task);
    }

    public Task updateTask(int id, String title, String description, String category, Priority priority, Status status, LocalDate dueDate)
            throws TaskStorageException, TaskNotFoundException, InvalidTaskDataException {
        Optional<Task> existingOpt = repository.findById(id);
        if (existingOpt.isEmpty()) {
            throw new TaskNotFoundException("Task with ID " + id + " does not exist.");
        }

        Task task = existingOpt.get();
        task.setTitle(title);
        task.setDescription(description);
        task.setCategory(category);
        task.setPriority(priority);
        task.setStatus(status);
        task.setDueDate(dueDate);

        return repository.update(task);
    }

    public Task markTaskStatus(int id, Status status) throws TaskStorageException, TaskNotFoundException, InvalidTaskDataException {
        Optional<Task> existingOpt = repository.findById(id);
        if (existingOpt.isEmpty()) {
            throw new TaskNotFoundException("Task with ID " + id + " does not exist.");
        }

        Task task = existingOpt.get();
        task.setStatus(status);
        return repository.update(task);
    }

    public boolean deleteTask(int id) throws TaskStorageException, TaskNotFoundException {
        return repository.deleteById(id);
    }

    public List<Task> searchTasks(String query) throws TaskStorageException {
        if (query == null || query.trim().isEmpty()) {
            return getAllTasks();
        }
        String q = query.trim().toLowerCase();
        return getAllTasks().stream()
                .filter(t -> t.getTitle().toLowerCase().contains(q) ||
                             t.getDescription().toLowerCase().contains(q) ||
                             t.getCategory().toLowerCase().contains(q))
                .collect(Collectors.toList());
    }

    public List<Task> filterTasks(Status status, Priority priority, String category) throws TaskStorageException {
        return getAllTasks().stream()
                .filter(t -> status == null || t.getStatus() == status)
                .filter(t -> priority == null || t.getPriority() == priority)
                .filter(t -> category == null || category.trim().isEmpty() || t.getCategory().equalsIgnoreCase(category.trim()))
                .collect(Collectors.toList());
    }

    public List<Task> getSortedTasks(Comparator<Task> comparator) throws TaskStorageException {
        List<Task> tasks = new ArrayList<>(getAllTasks());
        tasks.sort(comparator);
        return tasks;
    }

    public void backupData() throws TaskStorageException {
        repository.createBackup();
    }

    public Map<String, Object> getStatistics() throws TaskStorageException {
        List<Task> tasks = getAllTasks();
        Map<String, Object> stats = new HashMap<>();

        long total = tasks.size();
        long completed = tasks.stream().filter(t -> t.getStatus() == Status.COMPLETED).count();
        long inProgress = tasks.stream().filter(t -> t.getStatus() == Status.IN_PROGRESS).count();
        long pending = tasks.stream().filter(t -> t.getStatus() == Status.PENDING).count();
        long highPriority = tasks.stream().filter(t -> t.getPriority() == Priority.HIGH || t.getPriority() == Priority.URGENT).count();
        
        LocalDate today = LocalDate.now();
        long overdue = tasks.stream()
                .filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today) && t.getStatus() != Status.COMPLETED)
                .count();

        stats.put("total", total);
        stats.put("completed", completed);
        stats.put("inProgress", inProgress);
        stats.put("pending", pending);
        stats.put("highPriority", highPriority);
        stats.put("overdue", overdue);
        stats.put("storagePath", repository.getStoragePath());

        return stats;
    }

    public TaskRepository getRepository() {
        return repository;
    }
}
