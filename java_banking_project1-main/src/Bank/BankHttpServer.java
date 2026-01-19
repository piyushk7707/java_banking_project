package Bank;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

public class BankHttpServer {

    private static AuthService authService;

    // DB config (use same values you already set)
    private static final String JDBC_URL = "jdbc:mysql://localhost:3306/bankapp?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DB_USER = "bankuser";
    private static final String DB_PASS = "BankUserPass1!";

    public static void main(String[] args) throws Exception {
        int port = 8000;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        System.out.println("HTTP server started on http://localhost:" + port);

        // Initialize AuthServiceImpl (MySQL)
        authService = new AuthServiceImpl(JDBC_URL, DB_USER, DB_PASS);

        // Ensure required tables exist for customers/accounts/beneficiaries
        ensureTables();

        // -------------------------------------------------------------------
        // Register API contexts first (so /api/* handled by the backend)
        // -------------------------------------------------------------------
        server.createContext("/api/auth/register", new AuthRegisterHandler());
        server.createContext("/api/auth/login", new AuthLoginHandler());

        server.createContext("/api/customers", new CustomersHandler());
        server.createContext("/api/accounts", new AccountsHandler());
        server.createContext("/api/beneficiaries", new BeneficiariesHandler());
        server.createContext("/api/transactions/transfer", new TransferHandler());

        // -------------------------------------------------------------------
        // Static file server - register last so API endpoints take precedence
        // -------------------------------------------------------------------
        server.createContext("/", new StaticHandler("web_frontend", "/signup.html"));

        server.setExecutor(null);
        server.start();
    }

    // ---------- DB helpers ----------
    private static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(JDBC_URL, DB_USER, DB_PASS);
    }

    private static void ensureTables() throws SQLException {
        try (Connection c = getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS customers (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(200) NOT NULL, contact VARCHAR(100), address VARCHAR(500))");
            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS accounts (id INT AUTO_INCREMENT PRIMARY KEY, customer_id INT NOT NULL, type VARCHAR(50), balance DOUBLE DEFAULT 0, FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE)");
            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS beneficiaries (id INT AUTO_INCREMENT PRIMARY KEY, customer_id INT NOT NULL, name VARCHAR(200) NOT NULL, account_number VARCHAR(200) NOT NULL, bank_details VARCHAR(500), FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE)");
            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS transactions (id INT AUTO_INCREMENT PRIMARY KEY, from_account INT, to_account INT, amount DOUBLE, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    // ---------- Static file handler ----------
    static class StaticHandler implements HttpHandler {
        private final String root;
        private final String defaultPage;

        public StaticHandler(String root, String defaultPage) {
            this.root = root;
            this.defaultPage = defaultPage;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();
            if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String path = exchange.getRequestURI().getPath();
            if (path.equals("/"))
                path = defaultPage;
            path = path.replace("/", File.separator).replace("..", "");

            File f = new File(root + File.separator + path);
            if (!f.exists() || f.isDirectory()) {
                System.out.println("[404] File not found: " + f.getAbsolutePath());
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            String contentType = guessContentType(path);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, f.length());
            try (OutputStream os = exchange.getResponseBody(); FileInputStream fis = new FileInputStream(f)) {
                byte[] buffer = new byte[8192];
                int r;
                while ((r = fis.read(buffer)) != -1)
                    os.write(buffer, 0, r);
            }
        }
    }

    private static String guessContentType(String path) {
        if (path.endsWith(".css"))
            return "text/css";
        if (path.endsWith(".js"))
            return "application/javascript";
        if (path.endsWith(".png"))
            return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg"))
            return "image/jpeg";
        if (path.endsWith(".svg"))
            return "image/svg+xml";
        return "text/html";
    }

    // ---------- Auth handlers ----------
    static class AuthRegisterHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }
                Map<String, String> form = parseForm(exchange.getRequestBody());
                String username = form.getOrDefault("username", "");
                String email = form.getOrDefault("email", "");
                String password = form.getOrDefault("password", "");
                if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
                    sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Missing fields\"}");
                    return;
                }
                if (authService.findByUsername(username) != null) {
                    sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Username taken\"}");
                    return;
                }
                if (authService.findByEmail(email) != null) {
                    sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Email taken\"}");
                    return;
                }
                String hash = AuthServiceImpl.hashPassword(password);
                User u = new User(username, email, hash);
                int id = authService.createUser(u);
                String token = authService.createSessionToken(id);
                sendJson(exchange, 200, "{\"status\":\"ok\",\"token\":\"" + token + "\"}");
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Server error\"}");
            }
        }
    }

    static class AuthLoginHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }
                Map<String, String> form = parseForm(exchange.getRequestBody());
                String username = form.getOrDefault("username", "");
                String password = form.getOrDefault("password", "");
                User u = authService.findByUsername(username);
                if (u == null || !AuthServiceImpl.checkPassword(password, u.getPasswordHash())) {
                    sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Invalid credentials\"}");
                    return;
                }
                String token = authService.createSessionToken(u.getId());
                sendJson(exchange, 200, "{\"status\":\"ok\",\"token\":\"" + token + "\"}");
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Server error\"}");
            }
        }
    }

    // ---------- Customers ----------
    static class CustomersHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String method = exchange.getRequestMethod();
                if ("GET".equalsIgnoreCase(method)) {
                    try (Connection c = getConnection();
                            PreparedStatement ps = c
                                    .prepareStatement("SELECT id, name, contact, address FROM customers");
                            ResultSet rs = ps.executeQuery()) {
                        StringBuilder sb = new StringBuilder();
                        sb.append("[");
                        boolean first = true;
                        while (rs.next()) {
                            if (!first)
                                sb.append(",");
                            first = false;
                            sb.append("{")
                                    .append("\"id\":").append(rs.getInt("id")).append(",")
                                    .append("\"name\":\"").append(escapeJson(rs.getString("name"))).append("\",")
                                    .append("\"contact\":\"").append(escapeJson(rs.getString("contact"))).append("\",")
                                    .append("\"address\":\"").append(escapeJson(rs.getString("address"))).append("\"")
                                    .append("}");
                        }
                        sb.append("]");
                        sendJson(exchange, 200, sb.toString());
                    } catch (SQLException ex) {
                        ex.printStackTrace();
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
                    }
                    return;
                } else if ("POST".equalsIgnoreCase(method)) {
                    Map<String, String> form = parseForm(exchange.getRequestBody());
                    String name = form.getOrDefault("name", "");
                    String contact = form.getOrDefault("contact", "");
                    String address = form.getOrDefault("address", "");
                    if (name.isEmpty()) {
                        sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Missing name\"}");
                        return;
                    }
                    try (Connection c = getConnection();
                            PreparedStatement ps = c.prepareStatement(
                                    "INSERT INTO customers (name, contact, address) VALUES (?, ?, ?)",
                                    Statement.RETURN_GENERATED_KEYS)) {
                        ps.setString(1, name);
                        ps.setString(2, contact);
                        ps.setString(3, address);
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) {
                                int id = keys.getInt(1);
                                sendJson(exchange, 200, "{\"status\":\"ok\",\"id\":" + id + "}");
                                return;
                            }
                        }
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Failed to create\"}");
                    } catch (SQLException ex) {
                        ex.printStackTrace();
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
                    }
                    return;
                } else {
                    exchange.sendResponseHeaders(405, -1);
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Server error\"}");
            }
        }
    }

    // ---------- Accounts ----------
    static class AccountsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String method = exchange.getRequestMethod();
                if ("GET".equalsIgnoreCase(method)) {
                    try (Connection c = getConnection();
                            PreparedStatement ps = c
                                    .prepareStatement("SELECT id, customer_id, type, balance FROM accounts");
                            ResultSet rs = ps.executeQuery()) {
                        StringBuilder sb = new StringBuilder();
                        sb.append("[");
                        boolean first = true;
                        while (rs.next()) {
                            if (!first)
                                sb.append(",");
                            first = false;
                            sb.append("{")
                                    .append("\"id\":").append(rs.getInt("id")).append(",")
                                    .append("\"customerId\":").append(rs.getInt("customer_id")).append(",")
                                    .append("\"type\":\"").append(escapeJson(rs.getString("type"))).append("\",")
                                    .append("\"balance\":").append(rs.getDouble("balance"))
                                    .append("}");
                        }
                        sb.append("]");
                        sendJson(exchange, 200, sb.toString());
                    } catch (SQLException ex) {
                        ex.printStackTrace();
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
                    }
                    return;
                } else if ("POST".equalsIgnoreCase(method)) {
                    Map<String, String> form = parseForm(exchange.getRequestBody());
                    String customerId = form.getOrDefault("customerId", "0");
                    String type = form.getOrDefault("type", "");
                    String balance = form.getOrDefault("balance", "0");
                    try (Connection c = getConnection();
                            PreparedStatement ps = c.prepareStatement(
                                    "INSERT INTO accounts (customer_id, type, balance) VALUES (?, ?, ?)",
                                    Statement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, Integer.parseInt(customerId));
                        ps.setString(2, type);
                        ps.setDouble(3, Double.parseDouble(balance));
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) {
                                int id = keys.getInt(1);
                                sendJson(exchange, 200, "{\"status\":\"ok\",\"id\":" + id + "}");
                                return;
                            }
                        }
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Failed to create account\"}");
                    } catch (SQLException | NumberFormatException ex) {
                        ex.printStackTrace();
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
                    }
                    return;
                } else {
                    exchange.sendResponseHeaders(405, -1);
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Server error\"}");
            }
        }
    }

    // ---------- Beneficiaries ----------
    static class BeneficiariesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String method = exchange.getRequestMethod();
                if ("GET".equalsIgnoreCase(method)) {
                    try (Connection c = getConnection();
                            PreparedStatement ps = c.prepareStatement(
                                    "SELECT id, customer_id, name, account_number, bank_details FROM beneficiaries");
                            ResultSet rs = ps.executeQuery()) {
                        StringBuilder sb = new StringBuilder();
                        sb.append("[");
                        boolean first = true;
                        while (rs.next()) {
                            if (!first)
                                sb.append(",");
                            first = false;
                            sb.append("{")
                                    .append("\"id\":").append(rs.getInt("id")).append(",")
                                    .append("\"customerId\":").append(rs.getInt("customer_id")).append(",")
                                    .append("\"name\":\"").append(escapeJson(rs.getString("name"))).append("\",")
                                    .append("\"accountNumber\":\"").append(escapeJson(rs.getString("account_number")))
                                    .append("\",")
                                    .append("\"bankDetails\":\"").append(escapeJson(rs.getString("bank_details")))
                                    .append("\"")
                                    .append("}");
                        }
                        sb.append("]");
                        sendJson(exchange, 200, sb.toString());
                    } catch (SQLException ex) {
                        ex.printStackTrace();
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
                    }
                    return;
                } else if ("POST".equalsIgnoreCase(method)) {
                    Map<String, String> form = parseForm(exchange.getRequestBody());
                    String customerId = form.getOrDefault("customerId", "0");
                    String name = form.getOrDefault("name", "");
                    String accountNumber = form.getOrDefault("accountNumber", "");
                    String bankDetails = form.getOrDefault("bankDetails", "");
                    try (Connection c = getConnection();
                            PreparedStatement ps = c.prepareStatement(
                                    "INSERT INTO beneficiaries (customer_id, name, account_number, bank_details) VALUES (?, ?, ?, ?)",
                                    Statement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, Integer.parseInt(customerId));
                        ps.setString(2, name);
                        ps.setString(3, accountNumber);
                        ps.setString(4, bankDetails);
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) {
                                int id = keys.getInt(1);
                                sendJson(exchange, 200, "{\"status\":\"ok\",\"id\":" + id + "}");
                                return;
                            }
                        }
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Failed to create beneficiary\"}");
                    } catch (SQLException | NumberFormatException ex) {
                        ex.printStackTrace();
                        sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
                    }
                    return;
                } else {
                    exchange.sendResponseHeaders(405, -1);
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Server error\"}");
            }
        }
    }

    // ---------- Transfer ----------
    static class TransferHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }
                Map<String, String> form = parseForm(exchange.getRequestBody());
                int fromAccount = Integer.parseInt(form.getOrDefault("fromAccount", "0"));
                int toAccount = Integer.parseInt(form.getOrDefault("toAccount", "0"));
                double amount = Double.parseDouble(form.getOrDefault("amount", "0"));
                if (fromAccount <= 0 || toAccount <= 0 || amount <= 0) {
                    sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Invalid transfer data\"}");
                    return;
                }

                try (Connection c = getConnection()) {
                    c.setAutoCommit(false);
                    try (PreparedStatement ps1 = c
                            .prepareStatement("SELECT balance FROM accounts WHERE id = ? FOR UPDATE")) {
                        ps1.setInt(1, fromAccount);
                        try (ResultSet rs = ps1.executeQuery()) {
                            if (!rs.next())
                                throw new SQLException("From account not found");
                            double fromBal = rs.getDouble("balance");
                            if (fromBal < amount)
                                throw new SQLException("Insufficient balance");
                        }
                    }
                    try (PreparedStatement ps2 = c
                            .prepareStatement("UPDATE accounts SET balance = balance - ? WHERE id = ?")) {
                        ps2.setDouble(1, amount);
                        ps2.setInt(2, fromAccount);
                        ps2.executeUpdate();
                    }
                    try (PreparedStatement ps3 = c
                            .prepareStatement("UPDATE accounts SET balance = balance + ? WHERE id = ?")) {
                        ps3.setDouble(1, amount);
                        ps3.setInt(2, toAccount);
                        ps3.executeUpdate();
                    }
                    try (PreparedStatement log = c.prepareStatement(
                            "INSERT INTO transactions (from_account, to_account, amount) VALUES (?, ?, ?)")) {
                        log.setInt(1, fromAccount);
                        log.setInt(2, toAccount);
                        log.setDouble(3, amount);
                        log.executeUpdate();
                    }
                    c.commit();
                    sendJson(exchange, 200, "{\"status\":\"ok\"}");
                } catch (SQLException ex) {
                    ex.printStackTrace();
                    sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Transfer failed: "
                            + escapeJson(ex.getMessage()) + "\"}");
                }
            } catch (NumberFormatException nfe) {
                sendJson(exchange, 400, "{\"status\":\"error\",\"message\":\"Invalid number format\"}");
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, "{\"status\":\"error\",\"message\":\"Server error\"}");
            }
        }
    }

    static class TransactionHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            try (Connection c = getConnection();
                    PreparedStatement ps = c.prepareStatement(
                            "SELECT id, from_account, to_account, amount, created_at FROM transactions ORDER BY created_at DESC");
                    ResultSet rs = ps.executeQuery()) {
                StringBuilder sb = new StringBuilder();
                sb.append("[");
                boolean first = true;
                while (rs.next()) {
                    if (!first)
                        sb.append(",");
                    first = false;
                    sb.append("{")
                            .append("\"id\":").append(rs.getInt("id")).append(",")
                            .append("\"fromAccount\":").append(rs.getInt("from_account")).append(",")
                            .append("\"toAccount\":").append(rs.getInt("to_account")).append(",")
                            .append("\"amount\":").append(rs.getDouble("amount")).append(",")
                            .append("\"createdAt\":\"").append(rs.getTimestamp("created_at")).append("\"")
                            .append("}");
                }
                sb.append("]");
                sendJson(ex, 200, sb.toString());
            } catch (SQLException e) {
                e.printStackTrace();
                sendJson(ex, 500, "{\"status\":\"error\",\"message\":\"DB error\"}");
            }
        }
    }

    // ---------- Utilities ----------
    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.getBytes().length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body.getBytes());
        }
    }

    private static Map<String, String> parseForm(InputStream is) throws IOException {
        String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> map = new HashMap<>();
        for (String pair : body.split("&")) {
            if (!pair.contains("="))
                continue;
            String[] p = pair.split("=", 2);
            String key = URLDecoder.decode(p[0], StandardCharsets.UTF_8);
            String val = p.length > 1 ? URLDecoder.decode(p[1], StandardCharsets.UTF_8) : "";
            map.put(key, val);
        }
        return map;
    }

    private static String escapeJson(String s) {
        if (s == null)
            return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
    // in BankHttpServer.register contexts

}
