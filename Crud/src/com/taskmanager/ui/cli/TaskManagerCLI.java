package com.taskmanager.ui.cli;

import com.taskmanager.exception.InvalidTaskDataException;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.service.TaskService;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Interactive Command-Line Interface for Task Management with ASCII formatting.
 */
public class TaskManagerCLI {
    private final TaskService taskService;
    private final Scanner scanner;

    public TaskManagerCLI(TaskService taskService) {
        this.taskService = taskService;
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("=================================================");
        System.out.println("   JAVA TASK CRUD PLATFORM (FILE I/O STORE)     ");
        System.out.println("=================================================");
        System.out.println("Persistent file path: " + taskService.getRepository().getStoragePath());

        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> listAllTasks();
                case "2" -> createNewTask();
                case "3" -> updateTask();
                case "4" -> changeTaskStatus();
                case "5" -> deleteTask();
                case "6" -> searchTasks();
                case "7" -> showStatistics();
                case "8" -> createBackup();
                case "9" -> {
                    System.out.println("Exiting Task Manager. All tasks remain safely stored in file!");
                    running = false;
                }
                default -> System.out.println("[!] Invalid choice. Please enter a number between 1 and 9.");
            }
        }
    }

    private void printMenu() {
        System.out.println("\n---------------- MAIN MENU ----------------");
        System.out.println("1. View All Tasks");
        System.out.println("2. Add New Task");
        System.out.println("3. Edit Task");
        System.out.println("4. Update Task Status");
        System.out.println("5. Delete Task");
        System.out.println("6. Search Tasks");
        System.out.println("7. View Dashboard Stats");
        System.out.println("8. Create Storage File Backup");
        System.out.println("9. Exit");
        System.out.print("Select an option (1-9): ");
    }

    private void listAllTasks() {
        try {
            List<Task> tasks = taskService.getAllTasks();
            if (tasks.isEmpty()) {
                System.out.println("\n[i] No tasks found in storage file.");
                return;
            }
            System.out.println("\n---------------- TASK LIST ----------------");
            System.out.printf("%-5s | %-20s | %-12s | %-10s | %-12s | %-10s%n",
                    "ID", "Title", "Category", "Priority", "Status", "Due Date");
            System.out.println("-----------------------------------------------------------------------------");
            for (Task t : tasks) {
                System.out.printf("%-5d | %-20s | %-12s | %-10s | %-12s | %-10s%n",
                        t.getId(),
                        truncate(t.getTitle(), 20),
                        truncate(t.getCategory(), 12),
                        t.getPriority(),
                        t.getStatus(),
                        t.getDueDate() != null ? t.getDueDate() : "None");
            }
        } catch (TaskStorageException e) {
            System.out.println("[ERROR] File operation failed: " + e.getMessage());
        }
    }

    private void createNewTask() {
        System.out.println("\n--- Add New Task ---");
        try {
            System.out.print("Enter Title (required): ");
            String title = scanner.nextLine();

            System.out.print("Enter Description: ");
            String description = scanner.nextLine();

            System.out.print("Enter Category (e.g., Work, Personal, Bug): ");
            String category = scanner.nextLine();

            System.out.print("Enter Priority (LOW, MEDIUM, HIGH, URGENT) [MEDIUM]: ");
            String prioStr = scanner.nextLine();
            Priority priority = Priority.fromString(prioStr);

            System.out.print("Enter Due Date (YYYY-MM-DD) or leave empty: ");
            String dueStr = scanner.nextLine().trim();
            LocalDate dueDate = dueStr.isEmpty() ? null : LocalDate.parse(dueStr);

            Task task = taskService.createTask(title, description, category, priority, dueDate);
            System.out.println("[SUCCESS] Task created & saved to file with ID: " + task.getId());

        } catch (InvalidTaskDataException e) {
            System.out.println("[VALIDATION ERROR] " + e.getMessage());
        } catch (DateTimeParseException e) {
            System.out.println("[ERROR] Invalid date format. Use YYYY-MM-DD.");
        } catch (TaskStorageException e) {
            System.out.println("[FILE ERROR] Failed to write to text file: " + e.getMessage());
        }
    }

    private void updateTask() {
        System.out.print("\nEnter Task ID to Edit: ");
        try {
            int id = Integer.parseInt(scanner.nextLine().trim());
            Task existing = taskService.getTaskById(id).orElse(null);
            if (existing == null) {
                System.out.println("[ERROR] Task ID " + id + " not found.");
                return;
            }

            System.out.println("Editing Task ID " + id + " (" + existing.getTitle() + ")");
            System.out.print("New Title [" + existing.getTitle() + "]: ");
            String title = scanner.nextLine().trim();
            if (title.isEmpty()) title = existing.getTitle();

            System.out.print("New Description [" + existing.getDescription() + "]: ");
            String desc = scanner.nextLine().trim();
            if (desc.isEmpty()) desc = existing.getDescription();

            System.out.print("New Category [" + existing.getCategory() + "]: ");
            String cat = scanner.nextLine().trim();
            if (cat.isEmpty()) cat = existing.getCategory();

            System.out.print("New Priority (" + existing.getPriority() + ") [Press Enter to keep]: ");
            String prioStr = scanner.nextLine().trim();
            Priority priority = prioStr.isEmpty() ? existing.getPriority() : Priority.fromString(prioStr);

            System.out.print("New Status (" + existing.getStatus() + ") [Press Enter to keep]: ");
            String statusStr = scanner.nextLine().trim();
            Status status = statusStr.isEmpty() ? existing.getStatus() : Status.fromString(statusStr);

            System.out.print("New Due Date (YYYY-MM-DD) [" + (existing.getDueDate() != null ? existing.getDueDate() : "None") + "]: ");
            String dueStr = scanner.nextLine().trim();
            LocalDate dueDate = dueStr.isEmpty() ? existing.getDueDate() : LocalDate.parse(dueStr);

            Task updated = taskService.updateTask(id, title, desc, cat, priority, status, dueDate);
            System.out.println("[SUCCESS] Task #" + updated.getId() + " updated in storage file.");

        } catch (NumberFormatException e) {
            System.out.println("[ERROR] Please enter a valid numerical ID.");
        } catch (DateTimeParseException e) {
            System.out.println("[ERROR] Invalid date format. Use YYYY-MM-DD.");
        } catch (Exception e) {
            System.out.println("[ERROR] Update failed: " + e.getMessage());
        }
    }

    private void changeTaskStatus() {
        System.out.print("\nEnter Task ID to change status: ");
        try {
            int id = Integer.parseInt(scanner.nextLine().trim());
            System.out.println("Select New Status: 1. PENDING  2. IN_PROGRESS  3. COMPLETED  4. ARCHIVED");
            System.out.print("Choice (1-4): ");
            String stChoice = scanner.nextLine().trim();
            Status status = switch (stChoice) {
                case "1" -> Status.PENDING;
                case "2" -> Status.IN_PROGRESS;
                case "3" -> Status.COMPLETED;
                case "4" -> Status.ARCHIVED;
                default -> null;
            };

            if (status == null) {
                System.out.println("[ERROR] Invalid status choice.");
                return;
            }

            Task updated = taskService.markTaskStatus(id, status);
            System.out.println("[SUCCESS] Task #" + updated.getId() + " status updated to " + updated.getStatus());

        } catch (NumberFormatException e) {
            System.out.println("[ERROR] Invalid ID.");
        } catch (Exception e) {
            System.out.println("[ERROR] Failed to update status: " + e.getMessage());
        }
    }

    private void deleteTask() {
        System.out.print("\nEnter Task ID to Delete: ");
        try {
            int id = Integer.parseInt(scanner.nextLine().trim());
            System.out.print("Are you sure you want to delete Task #" + id + "? (y/N): ");
            String confirm = scanner.nextLine().trim();
            if (confirm.equalsIgnoreCase("y")) {
                taskService.deleteTask(id);
                System.out.println("[SUCCESS] Task #" + id + " permanently removed from text file storage.");
            } else {
                System.out.println("Deletion cancelled.");
            }
        } catch (Exception e) {
            System.out.println("[ERROR] Deletion failed: " + e.getMessage());
        }
    }

    private void searchTasks() {
        System.out.print("\nEnter keyword to search (Title, Desc, Category): ");
        String query = scanner.nextLine().trim();
        try {
            List<Task> results = taskService.searchTasks(query);
            System.out.println("Found " + results.size() + " matching task(s):");
            for (Task t : results) {
                System.out.println(" - " + t);
            }
        } catch (TaskStorageException e) {
            System.out.println("[ERROR] Search error: " + e.getMessage());
        }
    }

    private void showStatistics() {
        try {
            Map<String, Object> stats = taskService.getStatistics();
            System.out.println("\n================ DASHBOARD STATS ================");
            System.out.println("Total Tasks Stored: " + stats.get("total"));
            System.out.println("Pending Tasks:      " + stats.get("pending"));
            System.out.println("In Progress Tasks:  " + stats.get("inProgress"));
            System.out.println("Completed Tasks:    " + stats.get("completed"));
            System.out.println("High Priority:      " + stats.get("highPriority"));
            System.out.println("Overdue Tasks:      " + stats.get("overdue"));
            System.out.println("Storage File:       " + stats.get("storagePath"));
            System.out.println("=================================================");
        } catch (TaskStorageException e) {
            System.out.println("[ERROR] Failed to calculate stats: " + e.getMessage());
        }
    }

    private void createBackup() {
        try {
            taskService.backupData();
            System.out.println("[SUCCESS] Backup generated in data/ folder!");
        } catch (TaskStorageException e) {
            System.out.println("[ERROR] Backup failed: " + e.getMessage());
        }
    }

    private String truncate(String input, int length) {
        if (input == null) return "";
        return input.length() > length ? input.substring(0, length - 3) + "..." : input;
    }
}
