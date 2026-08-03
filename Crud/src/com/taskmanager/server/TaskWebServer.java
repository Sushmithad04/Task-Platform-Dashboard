package com.taskmanager.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.taskmanager.exception.InvalidTaskDataException;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.TaskStorageException;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.service.TaskService;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/**
 * Embedded HTTP Web Server & REST API hosting a modern HTML5/CSS3 Task Management Dashboard.
 */
public class TaskWebServer {
    private static final Logger LOGGER = Logger.getLogger(TaskWebServer.class.getName());
    private final TaskService taskService;
    private final int port;
    private HttpServer server;

    public TaskWebServer(TaskService taskService, int port) {
        this.taskService = taskService;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new StaticDashboardHandler());
        server.createContext("/api/tasks", new TasksApiHandler(taskService));
        server.createContext("/api/stats", new StatsApiHandler(taskService));

        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        LOGGER.info("Task Management Web Dashboard running on http://localhost:" + port);
        System.out.println("=================================================");
        System.out.println(" WEB DASHBOARD ONLINE: http://localhost:" + port);
        System.out.println(" Persistent text file: " + taskService.getRepository().getStoragePath());
        System.out.println("=================================================");
    }

    public void stop() {
        if (server != null) {
            server.stop(1);
        }
    }

    private static class StaticDashboardHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 455, "Method Not Allowed", "text/plain");
                return;
            }

            String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Java Task Platform - File Persistence</title>
                    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@300;400;500;600;700&display=swap" rel="stylesheet">
                    <style>
                        :root {
                            --bg: #0f172a;
                            --card: #1e293b;
                            --text: #f8fafc;
                            --muted: #94a3b8;
                            --accent: #3b82f6;
                            --success: #10b981;
                            --warning: #f59e0b;
                            --danger: #ef4444;
                            --border: #334155;
                        }
                        * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', sans-serif; }
                        body { background-color: var(--bg); color: var(--text); padding: 2rem; }
                        .header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 2rem; }
                        .title h1 { font-size: 1.8rem; font-weight: 700; }
                        .title p { color: var(--muted); font-size: 0.9rem; margin-top: 0.2rem; }
                        .stats-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 1rem; margin-bottom: 2rem; }
                        .stat-card { background: var(--card); border: 1px solid var(--border); border-radius: 12px; padding: 1.2rem; }
                        .stat-card .val { font-size: 1.8rem; font-weight: 700; color: var(--accent); }
                        .stat-card .lbl { font-size: 0.85rem; color: var(--muted); margin-top: 0.3rem; }
                        
                        .action-bar { display: flex; gap: 1rem; margin-bottom: 1.5rem; flex-wrap: wrap; justify-content: space-between; }
                        .form-group { display: flex; gap: 0.5rem; flex-grow: 1; max-width: 400px; }
                        input, select, textarea, button { background: var(--card); border: 1px solid var(--border); color: var(--text); padding: 0.6rem 1rem; border-radius: 8px; font-size: 0.9rem; outline: none; }
                        input:focus, select:focus, textarea:focus { border-color: var(--accent); }
                        button { background: var(--accent); color: white; font-weight: 600; cursor: pointer; border: none; transition: opacity 0.2s; }
                        button:hover { opacity: 0.9; }
                        button.danger { background: var(--danger); }
                        
                        .table-container { background: var(--card); border: 1px solid var(--border); border-radius: 12px; overflow: hidden; }
                        table { width: 100%; border-collapse: collapse; text-align: left; }
                        th { background: #0f172a; padding: 1rem; font-size: 0.85rem; color: var(--muted); text-transform: uppercase; letter-spacing: 0.05em; border-bottom: 1px solid var(--border); }
                        td { padding: 1rem; border-bottom: 1px solid var(--border); font-size: 0.9rem; }
                        tr:hover { background: #24334a; }
                        
                        .badge { padding: 0.25rem 0.6rem; border-radius: 20px; font-size: 0.75rem; font-weight: 600; display: inline-block; }
                        .badge.PENDING { background: rgba(245, 158, 11, 0.2); color: var(--warning); }
                        .badge.IN_PROGRESS { background: rgba(59, 130, 246, 0.2); color: var(--accent); }
                        .badge.COMPLETED { background: rgba(16, 185, 129, 0.2); color: var(--success); }
                        .badge.URGENT, .badge.HIGH { background: rgba(239, 68, 68, 0.2); color: var(--danger); }

                        .modal { display: none; position: fixed; inset: 0; background: rgba(0,0,0,0.7); place-items: center; }
                        .modal.active { display: grid; }
                        .modal-content { background: var(--card); padding: 2rem; border-radius: 12px; width: 100%; max-width: 500px; border: 1px solid var(--border); }
                        .modal-content h3 { margin-bottom: 1rem; }
                        .modal-content input, .modal-content select, .modal-content textarea { width: 100%; margin-bottom: 1rem; }
                    </style>
                </head>
                <body>
                    <div class="header">
                        <div class="title">
                            <h1>Task Platform Dashboard</h1>
                            <p>Java 21 File I/O Persistent Storage Engine</p>
                        </div>
                        <button onclick="openModal()">+ Add New Task</button>
                    </div>

                    <div class="stats-grid">
                        <div class="stat-card"><div class="val" id="st-total">0</div><div class="lbl">Total Tasks</div></div>
                        <div class="stat-card"><div class="val" id="st-pending" style="color:var(--warning)">0</div><div class="lbl">Pending</div></div>
                        <div class="stat-card"><div class="val" id="st-completed" style="color:var(--success)">0</div><div class="lbl">Completed</div></div>
                        <div class="stat-card"><div class="val" id="st-overdue" style="color:var(--danger)">0</div><div class="lbl">Overdue</div></div>
                    </div>

                    <div class="table-container">
                        <table>
                            <thead>
                                <tr>
                                    <th>ID</th>
                                    <th>Title</th>
                                    <th>Category</th>
                                    <th>Priority</th>
                                    <th>Status</th>
                                    <th>Due Date</th>
                                    <th>Actions</th>
                                </tr>
                            </thead>
                            <tbody id="task-tbody">
                                <tr><td colspan="7" style="text-align:center; padding:2rem;">Loading task data from text file...</td></tr>
                            </tbody>
                        </table>
                    </div>

                    <!-- Modal -->
                    <div class="modal" id="taskModal">
                        <div class="modal-content">
                            <h3 id="modalTitle">Create New Task</h3>
                            <input type="text" id="t-title" placeholder="Task Title *" required>
                            <input type="text" id="t-category" placeholder="Category (e.g. Work)">
                            <select id="t-priority">
                                <option value="LOW">LOW</option>
                                <option value="MEDIUM" selected>MEDIUM</option>
                                <option value="HIGH">HIGH</option>
                                <option value="URGENT">URGENT</option>
                            </select>
                            <input type="date" id="t-duedate">
                            <textarea id="t-desc" placeholder="Description..."></textarea>
                            <div style="display:flex; gap:0.5rem; justify-content:flex-end;">
                                <button type="button" style="background:var(--border);" onclick="closeModal()">Cancel</button>
                                <button type="button" onclick="saveTask()">Save to File</button>
                            </div>
                        </div>
                    </div>

                    <script>
                        async function loadData() {
                            const res = await fetch('/api/tasks');
                            const tasks = await res.json();
                            const tbody = document.getElementById('task-tbody');
                            tbody.innerHTML = tasks.length === 0 ? '<tr><td colspan="7" style="text-align:center; padding:2rem;">No tasks found in storage file.</td></tr>' : '';

                            tasks.forEach(t => {
                                const tr = document.createElement('tr');
                                tr.innerHTML = `
                                    <td>#${t.id}</td>
                                    <td><strong>${t.title}</strong><br><small style="color:var(--muted)">${t.description || ''}</small></td>
                                    <td>${t.category}</td>
                                    <td><span class="badge ${t.priority}">${t.priority}</span></td>
                                    <td>
                                        <select onchange="updateStatus(${t.id}, this.value)">
                                            <option value="PENDING" ${t.status==='PENDING'?'selected':''}>PENDING</option>
                                            <option value="IN_PROGRESS" ${t.status==='IN_PROGRESS'?'selected':''}>IN_PROGRESS</option>
                                            <option value="COMPLETED" ${t.status==='COMPLETED'?'selected':''}>COMPLETED</option>
                                            <option value="ARCHIVED" ${t.status==='ARCHIVED'?'selected':''}>ARCHIVED</option>
                                        </select>
                                    </td>
                                    <td>${t.dueDate || 'None'}</td>
                                    <td><button class="danger" onclick="deleteTask(${t.id})">Delete</button></td>
                                `;
                                tbody.appendChild(tr);
                            });

                            const sRes = await fetch('/api/stats');
                            const stats = await sRes.json();
                            document.getElementById('st-total').innerText = stats.total;
                            document.getElementById('st-pending').innerText = stats.pending;
                            document.getElementById('st-completed').innerText = stats.completed;
                            document.getElementById('st-overdue').innerText = stats.overdue;
                        }

                        function openModal() { document.getElementById('taskModal').classList.add('active'); }
                        function closeModal() { document.getElementById('taskModal').classList.remove('active'); }

                        async function saveTask() {
                            const title = document.getElementById('t-title').value;
                            if(!title) return alert('Title required!');
                            const category = document.getElementById('t-category').value;
                            const priority = document.getElementById('t-priority').value;
                            const dueDate = document.getElementById('t-duedate').value;
                            const description = document.getElementById('t-desc').value;

                            await fetch('/api/tasks', {
                                method: 'POST',
                                headers: {'Content-Type': 'application/json'},
                                body: JSON.stringify({title, category, priority, dueDate, description})
                            });
                            closeModal();
                            loadData();
                        }

                        async function updateStatus(id, status) {
                            await fetch('/api/tasks?id=' + id, {
                                method: 'PUT',
                                headers: {'Content-Type': 'application/json'},
                                body: JSON.stringify({status})
                            });
                            loadData();
                        }

                        async function deleteTask(id) {
                            if(confirm('Delete task #' + id + '? File will be updated.')) {
                                await fetch('/api/tasks?id=' + id, { method: 'DELETE' });
                                loadData();
                            }
                        }

                        loadData();
                    </script>
                </body>
                </html>
            """;
            sendResponse(exchange, 200, html, "text/html; charset=UTF-8");
        }
    }

    private static class TasksApiHandler implements HttpHandler {
        private final TaskService taskService;

        public TasksApiHandler(TaskService taskService) {
            this.taskService = taskService;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();

            try {
                if ("GET".equalsIgnoreCase(method)) {
                    List<Task> tasks = taskService.getAllTasks();
                    StringBuilder json = new StringBuilder("[");
                    for (int i = 0; i < tasks.size(); i++) {
                        Task t = tasks.get(i);
                        json.append(String.format("{\"id\":%d,\"title\":\"%s\",\"description\":\"%s\",\"category\":\"%s\",\"priority\":\"%s\",\"status\":\"%s\",\"dueDate\":\"%s\"}",
                                t.getId(),
                                escapeJson(t.getTitle()),
                                escapeJson(t.getDescription()),
                                escapeJson(t.getCategory()),
                                t.getPriority(),
                                t.getStatus(),
                                t.getDueDate() != null ? t.getDueDate().toString() : ""));
                        if (i < tasks.size() - 1) json.append(",");
                    }
                    json.append("]");
                    sendResponse(exchange, 200, json.toString(), "application/json");

                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    String title = extractJsonField(body, "title");
                    String desc = extractJsonField(body, "description");
                    String cat = extractJsonField(body, "category");
                    String prio = extractJsonField(body, "priority");
                    String due = extractJsonField(body, "dueDate");

                    LocalDate dueDate = (due == null || due.isEmpty()) ? null : LocalDate.parse(due);
                    Task task = taskService.createTask(title, desc, cat, Priority.fromString(prio), dueDate);
                    sendResponse(exchange, 201, "{\"status\":\"success\",\"id\":" + task.getId() + "}", "application/json");

                } else if ("PUT".equalsIgnoreCase(method)) {
                    String query = exchange.getRequestURI().getQuery();
                    int id = Integer.parseInt(query.split("=")[1]);
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    String statusStr = extractJsonField(body, "status");

                    if (statusStr != null) {
                        taskService.markTaskStatus(id, Status.fromString(statusStr));
                    }
                    sendResponse(exchange, 200, "{\"status\":\"updated\"}", "application/json");

                } else if ("DELETE".equalsIgnoreCase(method)) {
                    String query = exchange.getRequestURI().getQuery();
                    int id = Integer.parseInt(query.split("=")[1]);
                    taskService.deleteTask(id);
                    sendResponse(exchange, 200, "{\"status\":\"deleted\"}", "application/json");
                } else {
                    sendResponse(exchange, 405, "Method Not Allowed", "text/plain");
                }

            } catch (InvalidTaskDataException | TaskNotFoundException e) {
                sendResponse(exchange, 400, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}", "application/json");
            } catch (TaskStorageException e) {
                sendResponse(exchange, 500, "{\"error\":\"File storage failure: " + escapeJson(e.getMessage()) + "\"}", "application/json");
            } catch (Exception e) {
                sendResponse(exchange, 500, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}", "application/json");
            }
        }
    }

    private static class StatsApiHandler implements HttpHandler {
        private final TaskService taskService;

        public StatsApiHandler(TaskService taskService) {
            this.taskService = taskService;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                Map<String, Object> stats = taskService.getStatistics();
                String json = String.format("{\"total\":%s,\"pending\":%s,\"completed\":%s,\"overdue\":%s}",
                        stats.get("total"), stats.get("pending"), stats.get("completed"), stats.get("overdue"));
                sendResponse(exchange, 200, json, "application/json");
            } catch (TaskStorageException e) {
                sendResponse(exchange, 500, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}", "application/json");
            }
        }
    }

    private static void sendResponse(HttpExchange exchange, int statusCode, String responseText, String contentType) throws IOException {
        byte[] bytes = responseText.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String extractJsonField(String json, String field) {
        String key = "\"" + field + "\":";
        int idx = json.indexOf(key);
        if (idx == -1) return "";
        int start = idx + key.length();
        while (start < json.length() && (json.charAt(start) == ' ' || json.charAt(start) == '"')) {
            start++;
        }
        int end = start;
        while (end < json.length() && json.charAt(end) != '"' && json.charAt(end) != ',' && json.charAt(end) != '}') {
            end++;
        }
        return json.substring(start, end).trim();
    }

    private static String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }
}
