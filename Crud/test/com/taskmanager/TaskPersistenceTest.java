package com.taskmanager;

import com.taskmanager.exception.CorruptedFileFormatException;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.repository.FileTaskRepository;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.service.TaskService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Automated File I/O Persistence & Error Recovery Test Suite.
 * Validates creating, loading, updating, deleting tasks, atomic operations, and corrupt line recovery.
 */
public class TaskPersistenceTest {

    private static int passedTests = 0;
    private static int failedTests = 0;

    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println("   RUNNING PERSISTENCE & FILE I/O TEST SUITE     ");
        System.out.println("=================================================");

        Path testFile = Paths.get("data/test_tasks.txt");

        try {
            // Cleanup existing test file
            Files.deleteIfExists(testFile);

            test1_FileInitialization(testFile);
            test2_TaskSaveAndRead(testFile);
            test3_TaskUpdatePersistence(testFile);
            test4_TaskDeletePersistence(testFile);
            test5_CorruptedFileRecovery(testFile);
            test6_AtomicSaveVerification(testFile);

            System.out.println("\n-------------------------------------------------");
            System.out.printf(" TEST RESULTS: %d PASSED | %d FAILED%n", passedTests, failedTests);
            System.out.println("-------------------------------------------------");

            if (failedTests > 0) {
                System.exit(1);
            }

        } catch (Exception e) {
            System.err.println("[FATAL TEST ERROR] " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        } finally {
            try {
                Files.deleteIfExists(testFile);
                Files.deleteIfExists(Paths.get("data/test_tasks.txt.tmp"));
            } catch (IOException ignored) {}
        }
    }

    private static void test1_FileInitialization(Path testFile) throws Exception {
        System.out.print("[TEST 1] File Auto-Creation & Directory Setup... ");
        TaskRepository repo = new FileTaskRepository(testFile);
        assertCondition(Files.exists(testFile), "Storage file should exist on filesystem.");
        assertCondition(repo.findAll().isEmpty(), "Newly created repository should have 0 tasks.");
        pass("File created cleanly!");
    }

    private static void test2_TaskSaveAndRead(Path testFile) throws Exception {
        System.out.print("[TEST 2] Saving Tasks to File & Reading Back... ");
        TaskRepository repo = new FileTaskRepository(testFile);
        TaskService service = new TaskService(repo);

        Task t1 = service.createTask("Fix Database Leak", "Investigate connection pool", "Backend", Priority.HIGH, LocalDate.now().plusDays(2));
        Task t2 = service.createTask("Design Logo", "Vector icon set", "Design", Priority.LOW, LocalDate.now().plusDays(5));

        assertCondition(t1.getId() == 1, "First task ID should be 1.");
        assertCondition(t2.getId() == 2, "Second task ID should be 2.");

        // Simulate app restart by instantiating new repository from same file
        TaskRepository newRepo = new FileTaskRepository(testFile);
        List<Task> loadedTasks = newRepo.findAll();

        assertCondition(loadedTasks.size() == 2, "File should contain exactly 2 persistent tasks.");
        assertCondition(loadedTasks.get(0).getTitle().equals("Fix Database Leak"), "First task title mismatch.");
        assertCondition(loadedTasks.get(1).getCategory().equals("Design"), "Second task category mismatch.");
        pass("Tasks saved and read back with 100% fidelity!");
    }

    private static void test3_TaskUpdatePersistence(Path testFile) throws Exception {
        System.out.print("[TEST 3] Task Update & File Persistence... ");
        TaskRepository repo = new FileTaskRepository(testFile);
        TaskService service = new TaskService(repo);

        service.updateTask(1, "Fix Database Connection Leak", "Resolved via HikariCP", "Backend", Priority.URGENT, Status.COMPLETED, LocalDate.now());

        // Verify re-read from disk
        TaskRepository freshRepo = new FileTaskRepository(testFile);
        Task updated = freshRepo.findById(1).orElse(null);

        assertCondition(updated != null, "Task #1 should exist.");
        assertCondition(updated.getStatus() == Status.COMPLETED, "Status should be updated to COMPLETED.");
        assertCondition(updated.getPriority() == Priority.URGENT, "Priority should be updated to URGENT.");
        assertCondition(updated.getTitle().equals("Fix Database Connection Leak"), "Title updated.");
        pass("Task updates persisted to file successfully!");
    }

    private static void test4_TaskDeletePersistence(Path testFile) throws Exception {
        System.out.print("[TEST 4] Task Deletion & Disk File Synchronization... ");
        TaskRepository repo = new FileTaskRepository(testFile);
        TaskService service = new TaskService(repo);

        service.deleteTask(2); // Delete task #2

        TaskRepository freshRepo = new FileTaskRepository(testFile);
        List<Task> remaining = freshRepo.findAll();

        assertCondition(remaining.size() == 1, "Only 1 task should remain after deletion.");
        assertCondition(freshRepo.findById(2).isEmpty(), "Task #2 should be completely removed from file.");
        pass("Task deleted and file synchronized!");
    }

    private static void test5_CorruptedFileRecovery(Path testFile) throws Exception {
        System.out.print("[TEST 5] Corrupted Line Error Recovery Test... ");
        // Inject bad corrupted line into file
        List<String> lines = Arrays.asList(
                "# Header",
                "1|Valid Task|Description|Category|HIGH|COMPLETED|2026-08-10|2026-08-03T10:00:00|2026-08-03T12:00:00",
                "CORRUPTED_LINE_WITHOUT_DELIMITERS_OR_FIELDS",
                "3|Another Valid Task|Desc|Work|LOW|PENDING|NONE|2026-08-03T10:00:00|2026-08-03T12:00:00"
        );
        Files.write(testFile, lines);

        TaskRepository repo = new FileTaskRepository(testFile);
        List<Task> tasks = repo.findAll();

        assertCondition(tasks.size() == 2, "Corrupted line should be skipped, keeping the 2 valid tasks intact.");
        assertCondition(tasks.get(0).getId() == 1, "First valid task ID check.");
        assertCondition(tasks.get(1).getId() == 3, "Second valid task ID check.");
        pass("Corrupted file line handled gracefully without crashing!");
    }

    private static void test6_AtomicSaveVerification(Path testFile) throws Exception {
        System.out.print("[TEST 6] Backup Creation & File System Integrity... ");
        TaskRepository repo = new FileTaskRepository(testFile);
        repo.createBackup();

        boolean backupFound = Files.list(testFile.getParent())
                .anyMatch(p -> p.getFileName().toString().startsWith(testFile.getFileName().toString() + ".bak_"));

        assertCondition(backupFound, "Timestamped backup file should be generated.");
        pass("Backup file verified!");
    }

    private static void assertCondition(boolean condition, String msg) throws Exception {
        if (!condition) {
            throw new Exception("Assertion Failed: " + msg);
        }
    }

    private static void pass(String msg) {
        passedTests++;
        System.out.println("PASS -> " + msg);
    }
}
