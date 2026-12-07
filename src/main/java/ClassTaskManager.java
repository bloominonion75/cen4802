package main.java;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.logging.ConsoleHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

public class ClassTaskManager {
	
	private static final Logger LOGGER = Logger.getLogger(ClassTaskManager.class.getName());
	
	private static FileHandler fileHandler;
	
	private static void configureLogging() throws IOException {
		Path logDirectory = Path.of("logs");
		Files.createDirectories(logDirectory);
		
		fileHandler = new FileHandler("logs/task-manager.log", true);
		
		fileHandler.setFormatter(new SimpleFormatter());
		fileHandler.setLevel(Level.ALL);
		
		LOGGER.setUseParentHandlers(true);
		LOGGER.setLevel(Level.FINE);
		LOGGER.addHandler(fileHandler);
		
		LOGGER.info("Logging is configured. Log File is: logs/task-manager.log");
	}
	
	private static List<Task> tasks = new ArrayList<>();
	static int countTasks() {
		return tasks.size();
	}
	private static int nextId = 1;

	public static void main(String[] args) throws IOException {
		
		configureLogging();
		LOGGER.info("Adam's Task Manager app is starting!");
		
		tasks.add(new Task(1, "Complete and submit this assignment", false));
		tasks.add(new Task(2, "Do introduction work", false));
		tasks.add(new Task(3, "Study for the test", false));
		tasks.add(new Task(4, "Pet my cat Roxy :3 W Cat", false));
		
		nextId = 4;
		
		HttpServer server = HttpServer.create(new InetSocketAddress(8081), 0);
		
		server.createContext("/", ClassTaskManager::handleRequest);
		
		server.setExecutor(null);
		
		server.start();
		
		LOGGER.info("Your task manager is running at http://localhost:8081");
		
	}
	private static void handleRequest(HttpExchange exchange) throws IOException {
		
		String path = exchange.getRequestURI().getPath();
		String method = exchange.getRequestMethod();
		
		LOGGER.info("Recieved " + method + " request for " + path);
		
		try {
		if (path.equals("/complete")) {
			String query = exchange.getRequestURI().getQuery();
			
			if (query != null && query.startsWith("id=")) {
				try {
				int id = Integer.parseInt(query.substring(3));
				completeTask(id);
			} catch (NumberFormatException e) {
				LOGGER.log(Level.WARNING, "Invalid task ID in completion request: " + query, e);
			}
		} else {
			LOGGER.warning("completion request recieved without a valid task ID");
		}
		
		} else if (exchange.getRequestMethod().equalsIgnoreCase("POST")) {
			addTask(exchange);
		}
		
		String response = createPage();
		
		byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
		
		exchange.sendResponseHeaders(200, responseBytes.length);
		
		try (OutputStream output = exchange.getResponseBody()) {
		output.write(responseBytes);
	}
	
	} catch (IOException e) {
		LOGGER.log(Level.SEVERE, "I/O error while processing request: " + method + " " + path, e);
		throw e;
	
	}catch (RuntimeException e) {
		LOGGER.log(Level.SEVERE, "Unexpected error while processing request: " + method + " " + path, e);
		throw e;
	}}

	private static void completeTask(int id) {
		for (Task task : tasks) {
			if (task.getId() == id) {
				if (task.isCompleted()) {
					LOGGER.info("Task " + id + " was already completed: " + task.getDescription());
				} else {
				task.setCompleted(true);
				LOGGER.info("Task " + id + " completed: " + task.getDescription());
				}
				return;
			}
		}
		LOGGER.warning("Completion failed: no task found with ID, sorry " + id);
	}
	
	private static void addTask(HttpExchange exchange) throws IOException {
		String formData = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		
		String description = URLDecoder.decode(formData, StandardCharsets.UTF_8);
		
		if (description.startsWith("description=")) {
			description = description.substring("description=".length());
		}
		if (!description.isBlank()) {
			Task task = new Task(nextId++, description, false);
			tasks.add(task);
			
			LOGGER.info("Task added: ID=" + task.getId() + ", description=" + task.getDescription());
		} else {
			LOGGER.warning("Task creation rejected: empty description");
	}
	}
	
	private static String createPage() {
		LOGGER.fine("Rendering task page with " + tasks.size() + " tasks");
		StringBuilder html = new StringBuilder();
		
		html.append("<!DOCTYPE html>");
		html.append("<html>");
		html.append("<head>");
		html.append("<title>My Task Manager Ver. 2.0</title>");
		html.append("</head>");
		html.append("<body>");
		html.append("<h1>Adam's Task Manager Ver. 2.0</h1>");
		html.append("<h2>My Tasks for the week</h2>");
		
		html.append("<p id='task-counter'>Total tasks: ");
		html.append(countTasks(tasks));
	//	html.append(tasks.size());
		html.append("</p>");
		html.append("<ul>");
		
		for (Task task : tasks) {
			html.append("<li>");
			html.append(task.getId());
			html.append(": ");
			html.append(task.getDescription());
			if (task.isCompleted()) {
				html.append(" - completed!!");
			}else {
				html.append(" <a href='/complete?id=" + task.getId() + 
						"'>" + "<input type='checkbox'>" + "</a>");
			}
			html.append("</li>");
				
			
			
		}
		html.append("</ul>");
		html.append("<h2>Add a Task</h2>");
		html.append("<form method='POST'>");
		html.append("<input type='text' " + "name='description' " + "placeholder='Enter new task'>");
	//	html.append("<button type='submit'" + "Add Task" + "</button>");
		html.append("<button type='submit'>Add Task</button>");
		html.append("</form>");
		html.append("</body>");
		html.append("</html>");
		
		return html.toString();	
	}

public static int countTasks(List<Task> taskList) {
	return taskList.size();
}}
