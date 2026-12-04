
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.*;

public class Main {

    static StudentService service = new StudentService();
    static NotesService notesService = new NotesService();
    static BookmarkService bookmarkService = new BookmarkService();

    static final Path UPLOAD_DIR = Paths.get("uploads");
    static final int MAX_FILE_SIZE = 10 * 1024 * 1024;

    // ADMIN SESSION MANAGEMENT
    static final Map<String, Long> adminSessions =
        new ConcurrentHashMap<>();

    static final long ADMIN_SESSION_DURATION =
        8 * 60 * 60 * 1000L;

    static final SecureRandom secureRandom = new SecureRandom();

    public static void main(String[] args) throws Exception {

        HttpServer server = HttpServer.create(
            new InetSocketAddress(8000), 0
        );

        server.createContext("/api/register", Main::handleRegister);
        server.createContext("/api/login", Main::handleLogin);
        server.createContext("/api/profile", Main::handleProfile);
        server.createContext("/api/upload", Main::handleUpload);
        server.createContext("/api/notes", Main::handleGetNotes);
        server.createContext("/api/download", Main::handleDownload);
        server.createContext("/api/my-uploads", Main::handleMyUploads);

        // NOTES REQUEST API
        server.createContext("/api/notes/request", Main::handleNotesRequest);
        server.createContext("/api/my-requests", Main::handleStudentRequests);

        // ADMIN APIs
        server.createContext("/api/admin/login", Main::handleAdminLogin);
        server.createContext("/api/admin/requests", Main::handleAdminRequests);
        server.createContext("/api/admin/update-status", Main::handleAdminUpdateStatus);

        // ADMIN DASHBOARD STATISTICS API
        server.createContext("/api/admin/stats", Main::handleAdminStats);

        // SYLLABUS APIs
        server.createContext("/api/syllabus/progress", Main::handleSyllabusProgress);
        server.createContext("/api/syllabus", Main::handleGetSyllabus);

        // BOOKMARK APIs
        server.createContext("/api/bookmarks/add", Main::handleAddBookmark);
        server.createContext("/api/bookmarks/remove", Main::handleRemoveBookmark);
        server.createContext("/api/bookmarks", Main::handleGetBookmarks);

        Files.createDirectories(UPLOAD_DIR);

        server.start();

        System.out.println("NoteNest Server Started!");
        System.out.println("Server URL: http://localhost:8000");
    }

    // REGISTER API
    private static void handleRegister(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            Map<String, String> data = readFormData(exchange);

            String name = data.get("name");
            String email = data.get("email");
            String password = data.get("password");
            String department = data.get("department");
            String semesterText = data.get("semester");

            if (name == null || email == null || password == null ||
                department == null || semesterText == null ||
                name.isBlank() || email.isBlank() ||
                password.isBlank() || department.isBlank()) {

                sendResponse(exchange, 400, false, "All fields are required");
                return;
            }

            int semester = Integer.parseInt(semesterText);

            if (semester < 1 || semester > 8) {
                sendResponse(exchange, 400, false, "Invalid semester");
                return;
            }

            Student student = new Student(
                name, email, password, department, semester
            );

            boolean result = service.registerStudent(student);

            if (result) {
                sendResponse(exchange, 200, true, "Registration successful!");
            } else {
                sendResponse(exchange, 400, false,
                    "Registration failed. Email may already exist.");
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid semester");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Server error");
        }
    }

    // STUDENT LOGIN API
    private static void handleLogin(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            Map<String, String> data = readFormData(exchange);

            String email = data.get("email");
            String password = data.get("password");

            if (email == null || password == null ||
                email.isBlank() || password.isBlank()) {

                sendResponse(exchange, 400, false,
                    "Email and password are required");
                return;
            }

            boolean result = service.loginStudent(email, password);

            if (result) {
                sendResponse(exchange, 200, true, "Login successful!");
            } else {
                sendResponse(exchange, 401, false,
                    "Invalid email or password");
            }

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Server error");
        }
    }

    // STUDENT PROFILE API
    private static void handleProfile(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            Map<String, String> data = readFormData(exchange);
            String email = data.get("email");

            if (email == null || email.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            Map<String, Object> profile =
                service.getStudentProfile(email);

            if (profile == null) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            String json = "{"
                + "\"success\":true,"
                + "\"name\":\"" + escapeJson((String) profile.get("name")) + "\","
                + "\"email\":\"" + escapeJson((String) profile.get("email")) + "\","
                + "\"department\":\"" + escapeJson((String) profile.get("department")) + "\","
                + "\"semester\":" + profile.get("semester")
                + "}";

            sendJson(exchange, 200, json);

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Server error");
        }
    }

    // PDF UPLOAD API
    private static void handleUpload(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        Path savedFile = null;

        try {
            String contentType =
                exchange.getRequestHeaders().getFirst("Content-Type");

            if (contentType == null ||
                !contentType.toLowerCase().startsWith("multipart/form-data")) {

                sendResponse(exchange, 400, false,
                    "Multipart form data required");
                return;
            }

            Matcher boundaryMatcher =
                Pattern.compile("boundary=(?:\"([^\"]+)\"|([^;]+))")
                    .matcher(contentType);

            if (!boundaryMatcher.find()) {
                sendResponse(exchange, 400, false,
                    "Upload boundary missing");
                return;
            }

            String boundary = boundaryMatcher.group(1) != null
                ? boundaryMatcher.group(1)
                : boundaryMatcher.group(2).trim();

            byte[] body;

            try (InputStream input = exchange.getRequestBody()) {
                body = input.readNBytes(MAX_FILE_SIZE + 1024 * 1024 + 1);
            }

            if (body.length > MAX_FILE_SIZE + 1024 * 1024) {
                sendResponse(exchange, 413, false,
                    "Upload request is too large");
                return;
            }

            Map<String, String> fields = new HashMap<>();
            byte[] pdfBytes = null;

            String bodyText = new String(body, StandardCharsets.ISO_8859_1);

            String[] parts = bodyText.split(
                Pattern.quote("--" + boundary)
            );

            for (String part : parts) {

                if (part.equals("--") || part.isBlank()) continue;

                if (part.startsWith("\r\n")) {
                    part = part.substring(2);
                }

                if (part.endsWith("\r\n")) {
                    part = part.substring(0, part.length() - 2);
                }

                int headerEnd = part.indexOf("\r\n\r\n");
                if (headerEnd < 0) continue;

                String headers = part.substring(0, headerEnd);
                String value = part.substring(headerEnd + 4);

                Matcher nameMatcher = Pattern.compile(
                    "name=\"([^\"]+)\""
                ).matcher(headers);

                if (!nameMatcher.find()) continue;

                String fieldName = nameMatcher.group(1);

                if (headers.contains("filename=\"")) {

                    Matcher fileMatcher = Pattern.compile(
                        "filename=\"([^\"]*)\""
                    ).matcher(headers);

                    if (fileMatcher.find()) {
                        String filename = fileMatcher.group(1);

                        if (!filename.toLowerCase().endsWith(".pdf")) {
                            sendResponse(exchange, 400, false,
                                "Only PDF files are allowed");
                            return;
                        }

                        pdfBytes = value.getBytes(StandardCharsets.ISO_8859_1);
                    }

                } else {
                    fields.put(fieldName, value);
                }
            }

            String title = fields.get("title");
            String subject = fields.get("subject");
            String unitText = fields.get("unitNumber");
            String email = fields.get("email");

            if (title == null || title.isBlank() ||
                subject == null || subject.isBlank() ||
                unitText == null || email == null ||
                email.isBlank() || pdfBytes == null) {

                sendResponse(exchange, 400, false,
                    "All upload fields are required");
                return;
            }

            if (pdfBytes.length == 0 || pdfBytes.length > MAX_FILE_SIZE) {
                sendResponse(exchange, 400, false,
                    "PDF must be between 1 byte and 10 MB");
                return;
            }

            String signature = new String(
                pdfBytes, 0, Math.min(5, pdfBytes.length),
                StandardCharsets.ISO_8859_1
            );

            if (!signature.equals("%PDF-")) {
                sendResponse(exchange, 400, false, "Invalid PDF file");
                return;
            }

            int unitNumber = Integer.parseInt(unitText);

            if (unitNumber < 1 || unitNumber > 10) {
                sendResponse(exchange, 400, false, "Invalid unit number");
                return;
            }

            int studentId = service.getStudentId(email);

            if (studentId == -1) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            Files.createDirectories(UPLOAD_DIR);

            String storedFilename = UUID.randomUUID().toString() + ".pdf";
            savedFile = UPLOAD_DIR.resolve(storedFilename);

            Files.write(savedFile, pdfBytes);

            Notes note = new Notes(
                title, subject, unitNumber,
                savedFile.toString(), studentId
            );

            boolean result = notesService.uploadNote(note);

            if (result) {
                sendResponse(exchange, 200, true, "PDF uploaded successfully!");
            } else {
                Files.deleteIfExists(savedFile);
                sendResponse(exchange, 500, false,
                    "Failed to save note details");
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid unit number");
        } catch (Exception e) {
            if (savedFile != null) {
                Files.deleteIfExists(savedFile);
            }

            e.printStackTrace();
            sendResponse(exchange, 500, false, "Upload failed");
        }
    }

    // GET ALL UPLOADED NOTES API
    private static void handleGetNotes(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        String sql =
            "SELECT note_id, title, subject, unit_number, uploaded_at "
            + "FROM notes ORDER BY uploaded_at DESC";

        StringBuilder json = new StringBuilder("[");
        boolean first = true;

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) {
                sendResponse(exchange, 500, false,
                    "Database connection failed");
                return;
            }

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    if (!first) json.append(",");

                    json.append("{")
                        .append("\"noteId\":").append(rs.getInt("note_id")).append(",")
                        .append("\"title\":\"")
                        .append(escapeJson(rs.getString("title"))).append("\",")
                        .append("\"subject\":\"")
                        .append(escapeJson(rs.getString("subject"))).append("\",")
                        .append("\"unitNumber\":")
                        .append(rs.getInt("unit_number")).append(",")
                        .append("\"uploadedAt\":\"")
                        .append(escapeJson(rs.getTimestamp("uploaded_at").toString()))
                        .append("\"}");

                    first = false;
                }
            }

            json.append("]");
            sendJson(exchange, 200, json.toString());

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Unable to load notes");
        }
    }

    // MY UPLOADS API
    private static void handleMyUploads(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            String query = exchange.getRequestURI().getRawQuery();

            if (query == null || query.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            Map<String, String> params = new HashMap<>();

            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);

                String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                String value = parts.length > 1
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    : "";

                params.put(key, value);
            }

            String email = params.get("email");

            if (email == null || email.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            email = email.trim();

            System.out.println("My Uploads requested for: " + email);

            String sql =
                "SELECT n.note_id, n.title, n.subject, n.unit_number, n.uploaded_at "
                + "FROM notes n "
                + "JOIN students s ON n.uploaded_by = s.student_id "
                + "WHERE LOWER(TRIM(s.email)) = LOWER(TRIM(?)) "
                + "ORDER BY n.uploaded_at DESC";

            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            int count = 0;

            try (Connection con = DatabaseConnection.getConnection()) {

                if (con == null) {
                    sendResponse(exchange, 500, false,
                        "Database connection failed");
                    return;
                }

                try (PreparedStatement ps = con.prepareStatement(sql)) {

                    ps.setString(1, email);

                    try (ResultSet rs = ps.executeQuery()) {

                        while (rs.next()) {

                            if (!first) json.append(",");

                            json.append("{")
                                .append("\"noteId\":").append(rs.getInt("note_id")).append(",")
                                .append("\"title\":\"")
                                .append(escapeJson(rs.getString("title"))).append("\",")
                                .append("\"subject\":\"")
                                .append(escapeJson(rs.getString("subject"))).append("\",")
                                .append("\"unitNumber\":").append(rs.getInt("unit_number")).append(",")
                                .append("\"uploadedAt\":\"")
                                .append(escapeJson(rs.getTimestamp("uploaded_at").toString()))
                                .append("\"}");

                            first = false;
                            count++;
                        }
                    }
                }
            }

            json.append("]");

            System.out.println("My Uploads found: " + count);

            sendJson(exchange, 200, json.toString());

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Unable to load your uploads");
        }
    }

    // REQUEST NOTES API
    private static void handleNotesRequest(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            String requestBody = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
            );

            String email = getJsonValue(requestBody, "email");
            String subject = getJsonValue(requestBody, "subject");
            String unitText = getJsonValue(requestBody, "unitNumber");
            String topic = getJsonValue(requestBody, "topic");
            String description = getJsonValue(requestBody, "description");

            if (email == null || email.isBlank() ||
                subject == null || subject.isBlank() ||
                unitText == null || unitText.isBlank() ||
                topic == null || topic.isBlank()) {

                sendResponse(exchange, 400, false,
                    "All required fields must be filled");
                return;
            }

            int unitNumber = Integer.parseInt(unitText);

            if (unitNumber < 1 || unitNumber > 5) {
                sendResponse(exchange, 400, false, "Invalid unit number");
                return;
            }

            int studentId = service.getStudentId(email.trim());

            if (studentId == -1) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            boolean result = notesService.requestNotes(
                studentId,
                subject.trim(),
                unitNumber,
                topic.trim(),
                description == null ? "" : description.trim()
            );

            if (result) {
                sendResponse(exchange, 200, true,
                    "Notes request submitted successfully!");
            } else {
                sendResponse(exchange, 500, false,
                    "Unable to submit notes request");
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid unit number");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Request submission failed");
        }
    }

    // GET STUDENT NOTES REQUESTS API
    private static void handleStudentRequests(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            String query = exchange.getRequestURI().getRawQuery();

            if (query == null || query.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            Map<String, String> params = new HashMap<>();

            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);

                String key = URLDecoder.decode(
                    parts[0], StandardCharsets.UTF_8
                );

                String value = parts.length > 1
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    : "";

                params.put(key, value);
            }

            String email = params.get("email");

            if (email == null || email.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            email = email.trim();

            int studentId = service.getStudentId(email);

            if (studentId == -1) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            List<Map<String, Object>> requests =
                notesService.getStudentRequests(email);

            StringBuilder json = new StringBuilder();

            json.append("{\"success\":true,\"requests\":[");

            boolean first = true;

            for (Map<String, Object> request : requests) {

                if (!first) json.append(",");

                json.append("{")
                    .append("\"requestId\":").append(request.get("requestId")).append(",")
                    .append("\"subject\":\"")
                    .append(escapeJson(String.valueOf(request.get("subject")))).append("\",")
                    .append("\"unitNumber\":").append(request.get("unitNumber")).append(",")
                    .append("\"topic\":\"")
                    .append(escapeJson(String.valueOf(request.get("topic")))).append("\",")
                    .append("\"description\":\"")
                    .append(escapeJson(String.valueOf(request.get("description")))).append("\",")
                    .append("\"status\":\"")
                    .append(escapeJson(String.valueOf(request.get("status")))).append("\",")
                    .append("\"requestedAt\":\"")
                    .append(escapeJson(String.valueOf(request.get("requestedAt"))))
                    .append("\"}");

                first = false;
            }

            json.append("]}");

            sendJson(exchange, 200, json.toString());

            System.out.println("Student requests loaded for: " + email);

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to load your requests");
        }
    }

    // ADMIN LOGIN API
    private static void handleAdminLogin(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            String body = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
            );

            String username = getJsonValue(body, "username");
            String password = getJsonValue(body, "password");

            String correctUsername =
                System.getenv("NOTENEST_ADMIN_USERNAME");

            String correctPassword =
                System.getenv("NOTENEST_ADMIN_KEY");

            if (username == null || password == null ||
                username.isBlank() || password.isBlank()) {

                sendResponse(exchange, 400, false,
                    "Username and password are required");
                return;
            }

            if (correctUsername == null || correctPassword == null ||
                correctUsername.isBlank() || correctPassword.isBlank()) {

                System.out.println("Admin credentials are not configured.");

                sendResponse(exchange, 500, false,
                    "Admin login is not configured on the server");
                return;
            }

            if (!username.equals(correctUsername) ||
                !password.equals(correctPassword)) {

                sendResponse(exchange, 401, false,
                    "Invalid admin username or password");
                return;
            }

            byte[] randomBytes = new byte[32];
            secureRandom.nextBytes(randomBytes);

            StringBuilder tokenBuilder = new StringBuilder();

            for (byte b : randomBytes) {
                tokenBuilder.append(String.format("%02x", b & 0xff));
            }

            String token = tokenBuilder.toString();

            long now = System.currentTimeMillis();

            adminSessions.entrySet().removeIf(
                entry -> entry.getValue() < now
            );

            adminSessions.put(
                token,
                now + ADMIN_SESSION_DURATION
            );

            String json = "{"
                + "\"success\":true,"
                + "\"message\":\"Admin login successful\","
                + "\"token\":\"" + token + "\""
                + "}";

            sendJson(exchange, 200, json);

            System.out.println("Admin logged in successfully.");

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Admin login failed");
        }
    }

    // ADMIN DASHBOARD STATISTICS API
    private static void handleAdminStats(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        if (!isAdmin(exchange)) {
            sendResponse(exchange, 401, false,
                "Unauthorized admin access");
            return;
        }

        String sql =
            "SELECT "
            + "(SELECT COUNT(*) FROM students) AS total_students, "
            + "(SELECT COUNT(*) FROM notes) AS total_notes, "
            + "(SELECT COUNT(*) FROM notes_requests WHERE status = 'Pending') AS pending_requests, "
            + "(SELECT COUNT(*) FROM notes_requests WHERE status = 'Completed') AS completed_requests";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) {
                sendResponse(exchange, 500, false,
                    "Database connection failed");
                return;
            }

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    String json = "{"
                        + "\"success\":true,"
                        + "\"totalStudents\":" + rs.getInt("total_students") + ","
                        + "\"totalNotes\":" + rs.getInt("total_notes") + ","
                        + "\"pendingRequests\":" + rs.getInt("pending_requests") + ","
                        + "\"completedRequests\":" + rs.getInt("completed_requests")
                        + "}";

                    sendJson(exchange, 200, json);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to load dashboard statistics");
        }
    }

    // CHECK ADMIN TOKEN
    private static boolean isAdmin(HttpExchange exchange) {

        String authorization =
            exchange.getRequestHeaders().getFirst("Authorization");

        if (authorization == null ||
            !authorization.startsWith("Bearer ")) {
            return false;
        }

        String token = authorization.substring(7).trim();

        if (token.isBlank()) return false;

        Long expiry = adminSessions.get(token);

        if (expiry == null) return false;

        if (System.currentTimeMillis() > expiry) {
            adminSessions.remove(token);
            return false;
        }

        return true;
    }

    // ADMIN: GET ALL STUDENT REQUESTS
    private static void handleAdminRequests(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        if (!isAdmin(exchange)) {
            sendResponse(exchange, 401, false, "Unauthorized admin access");
            return;
        }

        try {
            List<Map<String, Object>> requests =
                notesService.getAllRequests();

            StringBuilder json = new StringBuilder();

            json.append("{\"success\":true,\"requests\":[");

            boolean first = true;

            for (Map<String, Object> request : requests) {

                if (!first) json.append(",");

                json.append("{")
                    .append("\"requestId\":").append(request.get("requestId")).append(",")
                    .append("\"studentName\":\"")
                    .append(escapeJson(String.valueOf(request.get("studentName")))).append("\",")
                    .append("\"email\":\"")
                    .append(escapeJson(String.valueOf(request.get("email")))).append("\",")
                    .append("\"subject\":\"")
                    .append(escapeJson(String.valueOf(request.get("subject")))).append("\",")
                    .append("\"unitNumber\":").append(request.get("unitNumber")).append(",")
                    .append("\"topic\":\"")
                    .append(escapeJson(String.valueOf(request.get("topic")))).append("\",")
                    .append("\"description\":\"")
                    .append(escapeJson(String.valueOf(request.get("description")))).append("\",")
                    .append("\"status\":\"")
                    .append(escapeJson(String.valueOf(request.get("status")))).append("\",")
                    .append("\"requestedAt\":\"")
                    .append(escapeJson(String.valueOf(request.get("requestedAt"))))
                    .append("\"}");

                first = false;
            }

            json.append("]}");

            sendJson(exchange, 200, json.toString());

            System.out.println("Admin loaded all student requests.");

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to load admin requests");
        }
    }

    // ADMIN: UPDATE REQUEST STATUS
    private static void handleAdminUpdateStatus(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        if (!isAdmin(exchange)) {
            sendResponse(exchange, 401, false, "Unauthorized admin access");
            return;
        }

        try {
            Map<String, String> data = readFormData(exchange);

            String requestIdText = data.get("requestId");
            String status = data.get("status");

            if (requestIdText == null || requestIdText.isBlank() ||
                status == null || status.isBlank()) {

                sendResponse(exchange, 400, false,
                    "Request ID and status are required");
                return;
            }

            int requestId = Integer.parseInt(requestIdText);

            if (requestId <= 0) {
                sendResponse(exchange, 400, false, "Invalid request ID");
                return;
            }

            if (!status.equals("Pending") &&
                !status.equals("Approved") &&
                !status.equals("Completed")) {

                sendResponse(exchange, 400, false, "Invalid status");
                return;
            }

            boolean updated =
                notesService.updateRequestStatus(requestId, status);

            if (updated) {
                sendResponse(exchange, 200, true,
                    "Request status updated successfully!");
            } else {
                sendResponse(exchange, 404, false,
                    "Request not found or status update failed");
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid request ID");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to update request status");
        }
    }

    // ADD BOOKMARK API
    private static void handleAddBookmark(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            Map<String, String> data = readFormData(exchange);

            String email = data.get("email");
            String noteIdText = data.get("noteId");

            if (email == null || email.isBlank() ||
                noteIdText == null || noteIdText.isBlank()) {

                sendResponse(exchange, 400, false,
                    "Email and note ID are required");
                return;
            }

            int noteId = Integer.parseInt(noteIdText);

            if (noteId <= 0) {
                sendResponse(exchange, 400, false, "Invalid note ID");
                return;
            }

            int studentId = service.getStudentId(email.trim());

            if (studentId == -1) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            boolean result =
                bookmarkService.addBookmark(studentId, noteId);

            if (result) {
                sendResponse(exchange, 200, true,
                    "Bookmark added successfully!");
            } else {
                sendResponse(exchange, 409, false,
                    "Bookmark already exists or could not be added");
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid note ID");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to add bookmark");
        }
    }

    // REMOVE BOOKMARK API
    private static void handleRemoveBookmark(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            Map<String, String> data = readFormData(exchange);

            String email = data.get("email");
            String noteIdText = data.get("noteId");

            if (email == null || email.isBlank() ||
                noteIdText == null || noteIdText.isBlank()) {

                sendResponse(exchange, 400, false,
                    "Email and note ID are required");
                return;
            }

            int noteId = Integer.parseInt(noteIdText);

            if (noteId <= 0) {
                sendResponse(exchange, 400, false, "Invalid note ID");
                return;
            }

            int studentId = service.getStudentId(email.trim());

            if (studentId == -1) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            boolean result =
                bookmarkService.removeBookmark(studentId, noteId);

            if (result) {
                sendResponse(exchange, 200, true,
                    "Bookmark removed successfully!");
            } else {
                sendResponse(exchange, 404, false,
                    "Bookmark not found");
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid note ID");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to remove bookmark");
        }
    }

    // GET STUDENT BOOKMARKS API
    private static void handleGetBookmarks(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            String query = exchange.getRequestURI().getRawQuery();

            if (query == null || query.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            Map<String, String> params = new HashMap<>();

            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);

                String key = URLDecoder.decode(
                    parts[0], StandardCharsets.UTF_8
                );

                String value = parts.length > 1
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    : "";

                params.put(key, value);
            }

            String email = params.get("email");

            if (email == null || email.isBlank()) {
                sendResponse(exchange, 400, false, "Email is required");
                return;
            }

            int studentId = service.getStudentId(email.trim());

            if (studentId == -1) {
                sendResponse(exchange, 404, false, "Student not found");
                return;
            }

            List<Map<String, Object>> bookmarks =
                bookmarkService.getBookmarks(studentId);

            StringBuilder json = new StringBuilder();

            json.append("{\"success\":true,\"bookmarks\":[");

            boolean first = true;

            for (Map<String, Object> bookmark : bookmarks) {

                if (!first) {
                    json.append(",");
                }

                json.append("{")
                    .append("\"bookmarkId\":")
                    .append(bookmark.get("bookmarkId")).append(",")

                    .append("\"noteId\":")
                    .append(bookmark.get("noteId")).append(",")

                    .append("\"title\":\"")
                    .append(escapeJson(String.valueOf(bookmark.get("title"))))
                    .append("\",")

                    .append("\"subject\":\"")
                    .append(escapeJson(String.valueOf(bookmark.get("subject"))))
                    .append("\",")

                    .append("\"unitNumber\":")
                    .append(bookmark.get("unitNumber")).append(",")

                    .append("\"bookmarkedAt\":\"")
                    .append(escapeJson(String.valueOf(bookmark.get("bookmarkedAt"))))
                    .append("\"}");

                first = false;
            }

            json.append("]}");

            sendJson(exchange, 200, json.toString());

            System.out.println(
                "Bookmarks loaded for: " + email
            );

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false,
                "Unable to load bookmarks");
        }
    }

    // READ JSON STRING VALUE
    private static String getJsonValue(String json, String key) {

        Pattern pattern = Pattern.compile(
            "\"" + Pattern.quote(key) +
            "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""
        );

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) return null;

        String value = matcher.group(1);

        return value.replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                    .replace("\\n", "\n")
                    .replace("\\r", "\r")
                    .replace("\\t", "\t");
    }

    // GET ALL SYLLABUS SUBJECTS
    private static void handleGetSyllabus(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        String sql =
            "SELECT subject_id, subject_name, semester "
            + "FROM syllabus_subjects ORDER BY subject_id";

        StringBuilder json = new StringBuilder("[");
        boolean firstSubject = true;

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) {
                sendResponse(exchange, 500, false,
                    "Database connection failed");
                return;
            }

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int subjectId = rs.getInt("subject_id");

                    if (!firstSubject) json.append(",");

                    json.append("{")
                        .append("\"subjectId\":").append(subjectId).append(",")
                        .append("\"subjectName\":\"")
                        .append(escapeJson(rs.getString("subject_name"))).append("\",")
                        .append("\"semester\":").append(rs.getInt("semester"))
                        .append(",\"units\":[");

                    String unitSql =
                        "SELECT unit_id, unit_number, unit_name "
                        + "FROM syllabus_units "
                        + "WHERE subject_id = ? ORDER BY unit_number";

                    try (PreparedStatement unitPs = con.prepareStatement(unitSql)) {

                        unitPs.setInt(1, subjectId);

                        try (ResultSet unitRs = unitPs.executeQuery()) {

                            boolean firstUnit = true;

                            while (unitRs.next()) {

                                if (!firstUnit) json.append(",");

                                json.append("{")
                                    .append("\"unitId\":").append(unitRs.getInt("unit_id")).append(",")
                                    .append("\"unitNumber\":").append(unitRs.getInt("unit_number")).append(",")
                                    .append("\"unitName\":\"")
                                    .append(escapeJson(unitRs.getString("unit_name")))
                                    .append("\"}");

                                firstUnit = false;
                            }
                        }
                    }

                    json.append("]}");
                    firstSubject = false;
                }
            }

            json.append("]");
            sendJson(exchange, 200, json.toString());

        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Unable to load syllabus");
        }
    }

    // STUDENT SYLLABUS PROGRESS
    private static void handleSyllabusProgress(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        String method = exchange.getRequestMethod();

        // GET STUDENT PROGRESS
        if (method.equalsIgnoreCase("GET")) {

            try {
                String query = exchange.getRequestURI().getRawQuery();

                if (query == null || query.isBlank()) {
                    sendResponse(exchange, 400, false, "Email is required");
                    return;
                }

                Map<String, String> params = new HashMap<>();

                for (String pair : query.split("&")) {

                    String[] parts = pair.split("=", 2);

                    String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);

                    String value = parts.length > 1
                        ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                        : "";

                    params.put(key, value);
                }

                String email = params.get("email");

                if (email == null || email.isBlank()) {
                    sendResponse(exchange, 400, false, "Email is required");
                    return;
                }

                int studentId = service.getStudentId(email.trim());

                if (studentId == -1) {
                    sendResponse(exchange, 404, false, "Student not found");
                    return;
                }

                String sql =
                    "SELECT unit_id, is_completed "
                    + "FROM student_unit_progress "
                    + "WHERE student_id = ?";

                StringBuilder json = new StringBuilder("[");
                boolean first = true;

                try (Connection con = DatabaseConnection.getConnection()) {

                    if (con == null) {
                        sendResponse(exchange, 500, false,
                            "Database connection failed");
                        return;
                    }

                    try (PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setInt(1, studentId);

                        try (ResultSet rs = ps.executeQuery()) {

                            while (rs.next()) {

                                if (!first) json.append(",");

                                json.append("{")
                                    .append("\"unitId\":").append(rs.getInt("unit_id")).append(",")
                                    .append("\"completed\":").append(rs.getBoolean("is_completed"))
                                    .append("}");

                                first = false;
                            }
                        }
                    }
                }

                json.append("]");
                sendJson(exchange, 200, json.toString());

            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, false, "Unable to load progress");
            }

            return;
        }

        // POST SAVE STUDENT PROGRESS
        if (method.equalsIgnoreCase("POST")) {

            try {
                Map<String, String> data = readFormData(exchange);

                String email = data.get("email");
                String unitIdText = data.get("unitId");
                String completedText = data.get("completed");

                if (email == null || email.isBlank() ||
                    unitIdText == null || completedText == null) {

                    sendResponse(exchange, 400, false,
                        "Email, unit ID and completed status are required");
                    return;
                }

                int unitId = Integer.parseInt(unitIdText);

                if (unitId <= 0) {
                    sendResponse(exchange, 400, false, "Invalid unit ID");
                    return;
                }

                boolean completed;

                if (completedText.equalsIgnoreCase("true") ||
                    completedText.equals("1")) {
                    completed = true;
                } else if (completedText.equalsIgnoreCase("false") ||
                           completedText.equals("0")) {
                    completed = false;
                } else {
                    sendResponse(exchange, 400, false,
                        "Invalid completed status");
                    return;
                }

                int studentId = service.getStudentId(email.trim());

                if (studentId == -1) {
                    sendResponse(exchange, 404, false, "Student not found");
                    return;
                }

                String sql =
                    "INSERT INTO student_unit_progress "
                    + "(student_id, unit_id, is_completed) "
                    + "VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE "
                    + "is_completed = VALUES(is_completed)";

                try (Connection con = DatabaseConnection.getConnection()) {

                    if (con == null) {
                        sendResponse(exchange, 500, false,
                            "Database connection failed");
                        return;
                    }

                    try (PreparedStatement ps = con.prepareStatement(sql)) {
                        ps.setInt(1, studentId);
                        ps.setInt(2, unitId);
                        ps.setBoolean(3, completed);
                        ps.executeUpdate();
                    }
                }

                sendResponse(exchange, 200, true,
                    "Syllabus progress saved successfully!");

            } catch (NumberFormatException e) {
                sendResponse(exchange, 400, false, "Invalid unit ID");
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, false,
                    "Unable to save progress");
            }

            return;
        }

        sendResponse(exchange, 405, false, "Method not allowed");
    }

    // DOWNLOAD PDF API
    private static void handleDownload(HttpExchange exchange)
            throws IOException {

        addCorsHeaders(exchange);

        if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendResponse(exchange, 405, false, "Method not allowed");
            return;
        }

        try {
            String query = exchange.getRequestURI().getRawQuery();

            if (query == null || !query.startsWith("id=")) {
                sendResponse(exchange, 400, false, "Note ID required");
                return;
            }

            int noteId = Integer.parseInt(
                URLDecoder.decode(query.substring(3), StandardCharsets.UTF_8)
            );

            String sql = "SELECT file_path FROM notes WHERE note_id = ?";

            try (Connection con = DatabaseConnection.getConnection()) {

                if (con == null) {
                    sendResponse(exchange, 500, false,
                        "Database connection failed");
                    return;
                }

                try (PreparedStatement ps = con.prepareStatement(sql)) {

                    ps.setInt(1, noteId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {
                            sendResponse(exchange, 404, false, "Note not found");
                            return;
                        }

                        Path file = Paths.get(rs.getString("file_path"))
                            .toAbsolutePath().normalize();

                        Path uploadFolder = UPLOAD_DIR
                            .toAbsolutePath().normalize();

                        if (!file.startsWith(uploadFolder) ||
                            !Files.isRegularFile(file)) {
                            sendResponse(exchange, 404, false, "PDF file not found");
                            return;
                        }

                        exchange.getResponseHeaders().set(
                            "Content-Type", "application/pdf"
                        );

                        exchange.getResponseHeaders().set(
                            "Content-Disposition",
                            "attachment; filename=\"NoteNest-Notes-" + noteId + ".pdf\""
                        );

                        exchange.sendResponseHeaders(200, Files.size(file));

                        try (InputStream in = Files.newInputStream(file);
                             OutputStream out = exchange.getResponseBody()) {
                            in.transferTo(out);
                        }
                    }
                }
            }

        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, false, "Invalid note ID");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, false, "Download failed");
        }
    }

    // READ FORM DATA
    private static Map<String, String> readFormData(
            HttpExchange exchange) throws IOException {

        String body = new String(
            exchange.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8
        );

        Map<String, String> data = new HashMap<>();

        for (String pair : body.split("&")) {

            String[] parts = pair.split("=", 2);

            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);

            String value = parts.length > 1
                ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                : "";

            data.put(key, value);
        }

        return data;
    }

    // CORS
    private static void addCorsHeaders(HttpExchange exchange) {

        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");

        exchange.getResponseHeaders().set(
            "Access-Control-Allow-Methods", "GET, POST, OPTIONS"
        );

        exchange.getResponseHeaders().set(
            "Access-Control-Allow-Headers", "Content-Type, Authorization"
        );
    }

    // JSON ESCAPE
    private static String escapeJson(String value) {

        if (value == null) return "";

        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }

    // SEND JSON
    private static void sendJson(
            HttpExchange exchange, int status, String json)
            throws IOException {

        byte[] response = json.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
            "Content-Type", "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(status, response.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }

    // SEND RESPONSE
    private static void sendResponse(
            HttpExchange exchange,
            int status,
            boolean success,
            String message) throws IOException {

        String json = "{\"success\":" + success +
            ",\"message\":\"" + escapeJson(message) + "\"}";

        sendJson(exchange, status, json);
    }
}
