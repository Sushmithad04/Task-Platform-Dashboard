package com.taskmanager.ui.gui;

import com.taskmanager.exception.InvalidTaskDataException;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.service.TaskService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/**
 * Modern Swing Graphical User Interface for Java Task Manager with File Persistence.
 */
public class TaskManagerGUI extends JFrame {
    private final TaskService taskService;

    private JTable taskTable;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> rowSorter;
    private JTextField searchField;
    private JComboBox<String> statusFilterCombo;
    private JComboBox<String> priorityFilterCombo;

    private JLabel totalTasksLabel;
    private JLabel pendingTasksLabel;
    private JLabel completedTasksLabel;
    private JLabel overdueTasksLabel;
    private JLabel statusBarLabel;

    public TaskManagerGUI(TaskService taskService) {
        this.taskService = taskService;

        setTitle("Task Manager - Java File I/O Persistence Platform");
        setSize(1100, 700);
        setMinimumSize(new Dimension(850, 550));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initComponents();
        loadTaskData();
    }

    private void initComponents() {
        setLayout(new BorderLayout());

        // Top Panel: Header & Dashboard Metrics
        JPanel headerContainer = new JPanel(new BorderLayout());
        headerContainer.setBackground(new Color(30, 41, 59)); // Slate dark
        headerContainer.setBorder(new EmptyBorder(15, 20, 15, 20));

        JLabel titleLabel = new JLabel("Task Management Dashboard");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        titleLabel.setForeground(Color.WHITE);

        JLabel subTitleLabel = new JLabel("Storage: " + taskService.getRepository().getStoragePath());
        subTitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subTitleLabel.setForeground(new Color(148, 163, 184));

        JPanel titlePanel = new JPanel(new GridLayout(2, 1));
        titlePanel.setOpaque(false);
        titlePanel.add(titleLabel);
        titlePanel.add(subTitleLabel);

        // Stats Panel Cards
        JPanel statsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 0));
        statsPanel.setOpaque(false);

        totalTasksLabel = createStatCard("Total", "0", new Color(59, 130, 246), statsPanel);
        pendingTasksLabel = createStatCard("Pending", "0", new Color(245, 158, 11), statsPanel);
        completedTasksLabel = createStatCard("Completed", "0", new Color(16, 185, 129), statsPanel);
        overdueTasksLabel = createStatCard("Overdue", "0", new Color(239, 68, 68), statsPanel);

        headerContainer.add(titlePanel, BorderLayout.WEST);
        headerContainer.add(statsPanel, BorderLayout.EAST);
        add(headerContainer, BorderLayout.NORTH);

        // Toolbar Panel: Search, Filter, Action Buttons
        JPanel toolbarPanel = new JPanel(new BorderLayout(10, 0));
        toolbarPanel.setBorder(new EmptyBorder(12, 20, 12, 20));
        toolbarPanel.setBackground(new Color(241, 245, 249));

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filterPanel.setOpaque(false);

        searchField = new JTextField(15);
        searchField.setToolTipText("Search title, desc, category...");
        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                applyFilters();
            }
        });

        statusFilterCombo = new JComboBox<>(new String[]{"All Statuses", "PENDING", "IN_PROGRESS", "COMPLETED", "ARCHIVED"});
        statusFilterCombo.addActionListener(e -> applyFilters());

        priorityFilterCombo = new JComboBox<>(new String[]{"All Priorities", "LOW", "MEDIUM", "HIGH", "URGENT"});
        priorityFilterCombo.addActionListener(e -> applyFilters());

        filterPanel.add(new JLabel("Search:"));
        filterPanel.add(searchField);
        filterPanel.add(new JLabel("Status:"));
        filterPanel.add(statusFilterCombo);
        filterPanel.add(new JLabel("Priority:"));
        filterPanel.add(priorityFilterCombo);

        // Action Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonPanel.setOpaque(false);

        JButton btnAdd = createStyledButton("Add Task", new Color(16, 185, 129), Color.WHITE);
        JButton btnEdit = createStyledButton("Edit Task", new Color(59, 130, 246), Color.WHITE);
        JButton btnDelete = createStyledButton("Delete", new Color(239, 68, 68), Color.WHITE);
        JButton btnBackup = createStyledButton("Backup File", new Color(107, 114, 128), Color.WHITE);
        JButton btnReload = createStyledButton("Reload File", new Color(71, 85, 105), Color.WHITE);

        btnAdd.addActionListener(e -> openAddDialog());
        btnEdit.addActionListener(e -> openEditDialog());
        btnDelete.addActionListener(e -> deleteSelectedTask());
        btnBackup.addActionListener(e -> createBackup());
        btnReload.addActionListener(e -> loadTaskData());

        buttonPanel.add(btnAdd);
        buttonPanel.add(btnEdit);
        buttonPanel.add(btnDelete);
        buttonPanel.add(btnBackup);
        buttonPanel.add(btnReload);

        toolbarPanel.add(filterPanel, BorderLayout.WEST);
        toolbarPanel.add(buttonPanel, BorderLayout.EAST);

        // Center Table Panel
        String[] columnNames = {"ID", "Title", "Category", "Priority", "Status", "Due Date", "Description"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Table read-only directly
            }
        };

        taskTable = new JTable(tableModel);
        taskTable.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        taskTable.setRowHeight(32);
        taskTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        taskTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        taskTable.getTableHeader().setReorderingAllowed(false);

        rowSorter = new TableRowSorter<>(tableModel);
        taskTable.setRowSorter(rowSorter);

        // Column formatting & renderers
        taskTable.getColumnModel().getColumn(0).setPreferredWidth(40);
        taskTable.getColumnModel().getColumn(1).setPreferredWidth(180);
        taskTable.getColumnModel().getColumn(2).setPreferredWidth(100);
        taskTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        taskTable.getColumnModel().getColumn(4).setPreferredWidth(100);
        taskTable.getColumnModel().getColumn(5).setPreferredWidth(100);
        taskTable.getColumnModel().getColumn(6).setPreferredWidth(220);

        taskTable.setDefaultRenderer(Object.class, new CustomTableCellRenderer());

        JScrollPane tableScrollPane = new JScrollPane(taskTable);
        tableScrollPane.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, new Color(226, 232, 240)));

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(toolbarPanel, BorderLayout.NORTH);
        centerPanel.add(tableScrollPane, BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);

        // Bottom Status Bar
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBorder(new EmptyBorder(6, 15, 6, 15));
        statusBar.setBackground(new Color(248, 250, 252));

        statusBarLabel = new JLabel("Ready. Storage File persistent and synchronized.");
        statusBarLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusBarLabel.setForeground(new Color(100, 116, 139));

        statusBar.add(statusBarLabel, BorderLayout.WEST);
        add(statusBar, BorderLayout.SOUTH);
    }

    private JLabel createStatCard(String title, String val, Color color, JPanel parent) {
        JPanel card = new JPanel(new GridLayout(2, 1));
        card.setPreferredSize(new Dimension(85, 45));
        card.setBackground(color);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(color.darker(), 1),
                new EmptyBorder(2, 6, 2, 6)
        ));

        JLabel valLbl = new JLabel(val, SwingConstants.CENTER);
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 16));
        valLbl.setForeground(Color.WHITE);

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        titleLbl.setForeground(new Color(241, 245, 249));

        card.add(valLbl);
        card.add(titleLbl);
        parent.add(card);

        return valLbl;
    }

    private JButton createStyledButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public void loadTaskData() {
        try {
            List<Task> tasks = taskService.getAllTasks();
            tableModel.setRowCount(0);
            for (Task t : tasks) {
                tableModel.addRow(new Object[]{
                        t.getId(),
                        t.getTitle(),
                        t.getCategory(),
                        t.getPriority(),
                        t.getStatus(),
                        t.getDueDate() != null ? t.getDueDate().toString() : "None",
                        t.getDescription()
                });
            }

            // Update stats
            Map<String, Object> stats = taskService.getStatistics();
            totalTasksLabel.setText(String.valueOf(stats.get("total")));
            pendingTasksLabel.setText(String.valueOf(stats.get("pending")));
            completedTasksLabel.setText(String.valueOf(stats.get("completed")));
            overdueTasksLabel.setText(String.valueOf(stats.get("overdue")));

            updateStatus("Loaded " + tasks.size() + " task(s) from persistent file successfully.");
        } catch (TaskStorageException e) {
            JOptionPane.showMessageDialog(this, "Failed to load tasks from text file: " + e.getMessage(), "File Storage Error", JOptionPane.ERROR_MESSAGE);
            updateStatus("[ERROR] File operation failed.");
        }
    }

    private void applyFilters() {
        String search = searchField.getText().trim();
        String status = (String) statusFilterCombo.getSelectedItem();
        String priority = (String) priorityFilterCombo.getSelectedItem();

        RowFilter<DefaultTableModel, Object> rf = new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ?> entry) {
                String title = entry.getStringValue(1).toLowerCase();
                String category = entry.getStringValue(2).toLowerCase();
                String prio = entry.getStringValue(3);
                String stat = entry.getStringValue(4);
                String desc = entry.getStringValue(6).toLowerCase();

                boolean matchesSearch = search.isEmpty() || title.contains(search.toLowerCase()) || desc.contains(search.toLowerCase()) || category.contains(search.toLowerCase());
                boolean matchesStatus = "All Statuses".equals(status) || stat.equalsIgnoreCase(status);
                boolean matchesPriority = "All Priorities".equals(priority) || prio.equalsIgnoreCase(priority);

                return matchesSearch && matchesStatus && matchesPriority;
            }
        };
        rowSorter.setRowFilter(rf);
    }

    private void openAddDialog() {
        JDialog dialog = new JDialog(this, "Create New Task", true);
        dialog.setSize(450, 420);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(7, 2, 10, 10));
        panel.setBorder(new EmptyBorder(15, 20, 15, 20));

        JTextField tfTitle = new JTextField();
        JTextArea taDesc = new JTextArea(3, 20);
        JTextField tfCat = new JTextField("General");
        JComboBox<Priority> cbPriority = new JComboBox<>(Priority.values());
        cbPriority.setSelectedItem(Priority.MEDIUM);

        JTextField tfDueDate = new JTextField(LocalDate.now().plusDays(3).toString());

        panel.add(new JLabel("Title*:"));
        panel.add(tfTitle);
        panel.add(new JLabel("Category:"));
        panel.add(tfCat);
        panel.add(new JLabel("Priority:"));
        panel.add(cbPriority);
        panel.add(new JLabel("Due Date (YYYY-MM-DD):"));
        panel.add(tfDueDate);
        panel.add(new JLabel("Description:"));
        panel.add(new JScrollPane(taDesc));

        JButton btnSave = createStyledButton("Save Task", new Color(16, 185, 129), Color.WHITE);
        JButton btnCancel = createStyledButton("Cancel", new Color(107, 114, 128), Color.WHITE);

        btnSave.addActionListener(e -> {
            try {
                String title = tfTitle.getText().trim();
                String category = tfCat.getText().trim();
                Priority prio = (Priority) cbPriority.getSelectedItem();
                String dueStr = tfDueDate.getText().trim();
                LocalDate dueDate = dueStr.isEmpty() ? null : LocalDate.parse(dueStr);
                String desc = taDesc.getText().trim();

                taskService.createTask(title, desc, category, prio, dueDate);
                loadTaskData();
                dialog.dispose();
                updateStatus("Created new task & saved to file: " + title);

            } catch (InvalidTaskDataException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Validation Error", JOptionPane.WARNING_MESSAGE);
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(dialog, "Invalid date format. Use YYYY-MM-DD", "Date Error", JOptionPane.ERROR_MESSAGE);
            } catch (TaskStorageException ex) {
                JOptionPane.showMessageDialog(dialog, "File write error: " + ex.getMessage(), "Storage Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        btnCancel.addActionListener(e -> dialog.dispose());

        panel.add(btnSave);
        panel.add(btnCancel);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void openEditDialog() {
        int selectedRow = taskTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a task from the table to edit.", "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int modelRow = taskTable.convertRowIndexToModel(selectedRow);
        int taskId = (int) tableModel.getValueAt(modelRow, 0);

        try {
            Task task = taskService.getTaskById(taskId).orElse(null);
            if (task == null) return;

            JDialog dialog = new JDialog(this, "Edit Task #" + taskId, true);
            dialog.setSize(450, 480);
            dialog.setLocationRelativeTo(this);

            JPanel panel = new JPanel(new GridLayout(8, 2, 10, 10));
            panel.setBorder(new EmptyBorder(15, 20, 15, 20));

            JTextField tfTitle = new JTextField(task.getTitle());
            JTextField tfCat = new JTextField(task.getCategory());
            JComboBox<Priority> cbPriority = new JComboBox<>(Priority.values());
            cbPriority.setSelectedItem(task.getPriority());
            JComboBox<Status> cbStatus = new JComboBox<>(Status.values());
            cbStatus.setSelectedItem(task.getStatus());
            JTextField tfDueDate = new JTextField(task.getDueDate() != null ? task.getDueDate().toString() : "");
            JTextArea taDesc = new JTextArea(task.getDescription(), 3, 20);

            panel.add(new JLabel("Title*:"));
            panel.add(tfTitle);
            panel.add(new JLabel("Category:"));
            panel.add(tfCat);
            panel.add(new JLabel("Priority:"));
            panel.add(cbPriority);
            panel.add(new JLabel("Status:"));
            panel.add(cbStatus);
            panel.add(new JLabel("Due Date (YYYY-MM-DD):"));
            panel.add(tfDueDate);
            panel.add(new JLabel("Description:"));
            panel.add(new JScrollPane(taDesc));

            JButton btnSave = createStyledButton("Update Task", new Color(59, 130, 246), Color.WHITE);
            JButton btnCancel = createStyledButton("Cancel", new Color(107, 114, 128), Color.WHITE);

            btnSave.addActionListener(e -> {
                try {
                    String title = tfTitle.getText().trim();
                    String category = tfCat.getText().trim();
                    Priority prio = (Priority) cbPriority.getSelectedItem();
                    Status stat = (Status) cbStatus.getSelectedItem();
                    String dueStr = tfDueDate.getText().trim();
                    LocalDate dueDate = dueStr.isEmpty() ? null : LocalDate.parse(dueStr);
                    String desc = taDesc.getText().trim();

                    taskService.updateTask(taskId, title, desc, category, prio, stat, dueDate);
                    loadTaskData();
                    dialog.dispose();
                    updateStatus("Updated task #" + taskId + " in text file.");

                } catch (InvalidTaskDataException ex) {
                    JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Validation Error", JOptionPane.WARNING_MESSAGE);
                } catch (DateTimeParseException ex) {
                    JOptionPane.showMessageDialog(dialog, "Invalid date format. Use YYYY-MM-DD", "Date Error", JOptionPane.ERROR_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, "Storage error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            });

            btnCancel.addActionListener(e -> dialog.dispose());

            panel.add(btnSave);
            panel.add(btnCancel);

            dialog.add(panel);
            dialog.setVisible(true);

        } catch (TaskStorageException e) {
            JOptionPane.showMessageDialog(this, "Failed to read task data: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSelectedTask() {
        int selectedRow = taskTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a task to delete.", "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int modelRow = taskTable.convertRowIndexToModel(selectedRow);
        int taskId = (int) tableModel.getValueAt(modelRow, 0);
        String taskTitle = (String) tableModel.getValueAt(modelRow, 1);

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to delete Task #" + taskId + " ('" + taskTitle + "')?\nThis operation updates the file persistently.",
                "Confirm Deletion",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                taskService.deleteTask(taskId);
                loadTaskData();
                updateStatus("Deleted task #" + taskId + " from storage file.");
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Failed to delete task: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void createBackup() {
        try {
            taskService.backupData();
            JOptionPane.showMessageDialog(this, "Backup timestamped file created in data/ folder!", "Backup Success", JOptionPane.INFORMATION_MESSAGE);
            updateStatus("Generated persistent backup file.");
        } catch (TaskStorageException e) {
            JOptionPane.showMessageDialog(this, "Backup creation failed: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateStatus(String msg) {
        statusBarLabel.setText("[" + java.time.LocalTime.now().toString().substring(0, 8) + "] " + msg);
    }

    private static class CustomTableCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            if (!isSelected) {
                if (row % 2 == 0) {
                    c.setBackground(Color.WHITE);
                } else {
                    c.setBackground(new Color(248, 250, 252));
                }

                // Highlight Status
                if (column == 4 && value != null) {
                    String stat = value.toString();
                    if ("COMPLETED".equalsIgnoreCase(stat)) {
                        c.setForeground(new Color(16, 185, 129));
                        setFont(getFont().deriveFont(Font.BOLD));
                    } else if ("IN_PROGRESS".equalsIgnoreCase(stat)) {
                        c.setForeground(new Color(59, 130, 246));
                        setFont(getFont().deriveFont(Font.BOLD));
                    } else if ("PENDING".equalsIgnoreCase(stat)) {
                        c.setForeground(new Color(217, 119, 6));
                    }
                } else if (column == 3 && value != null) {
                    String prio = value.toString();
                    if ("URGENT".equalsIgnoreCase(prio) || "HIGH".equalsIgnoreCase(prio)) {
                        c.setForeground(new Color(225, 29, 72));
                        setFont(getFont().deriveFont(Font.BOLD));
                    } else {
                        c.setForeground(new Color(51, 65, 85));
                    }
                } else {
                    c.setForeground(new Color(51, 65, 85));
                }
            }

            return c;
        }
    }
}
