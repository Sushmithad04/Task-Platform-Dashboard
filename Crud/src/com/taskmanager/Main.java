package com.taskmanager;

import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.repository.FileTaskRepository;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.server.TaskWebServer;
import com.taskmanager.service.TaskService;
import com.taskmanager.ui.cli.TaskManagerCLI;
import com.taskmanager.ui.gui.TaskManagerGUI;

import javax.swing.SwingUtilities;

/**
 * Main application entry point for Java Task CRUD Platform.
 * Command Line Options:
 *   java com.taskmanager.Main --gui   (Launches Swing Desktop GUI)
 *   java com.taskmanager.Main --cli   (Launches Terminal Menu CLI)
 *   java com.taskmanager.Main --web   (Launches Web Server Dashboard on port 8080)
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("[INFO] Initializing Java Task Management Platform with Text File Storage...");

        try {
            TaskRepository repository = new FileTaskRepository();
            TaskService taskService = new TaskService(repository);

            String mode = "--gui"; // Default mode
            if (args.length > 0) {
                mode = args[0].toLowerCase();
            }

            switch (mode) {
                case "--cli" -> {
                    TaskManagerCLI cli = new TaskManagerCLI(taskService);
                    cli.start();
                }
                case "--web" -> {
                    int port = 8080;
                    if (args.length > 1) {
                        try {
                            port = Integer.parseInt(args[1]);
                        } catch (NumberFormatException ignored) {}
                    }
                    TaskWebServer server = new TaskWebServer(taskService, port);
                    server.start();
                }
                case "--gui" -> {
                    SwingUtilities.invokeLater(() -> {
                        TaskManagerGUI gui = new TaskManagerGUI(taskService);
                        gui.setVisible(true);
                    });
                }
                default -> {
                    SwingUtilities.invokeLater(() -> {
                        TaskManagerGUI gui = new TaskManagerGUI(taskService);
                        gui.setVisible(true);
                    });
                }
            }

        } catch (TaskStorageException e) {
            System.err.println("[FATAL] Storage Initialization Error: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            System.err.println("[FATAL] Unexpected Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
