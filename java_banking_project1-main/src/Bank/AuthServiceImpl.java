package Bank;

import java.sql.*;
import java.util.*;
import java.security.SecureRandom;
import java.math.BigInteger;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;

public class AuthServiceImpl implements AuthService {

    private final String jdbcUrl;
    private final String dbUser;
    private final String dbPassword;

    // Simple in-memory session storage: token -> userId
    private Map<String, Integer> sessions = new HashMap<>();

    public AuthServiceImpl(String jdbcUrl, String dbUser, String dbPassword) throws Exception {
        this.jdbcUrl = jdbcUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        // Ensure JDBC driver present by loading MySQL driver class
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            try {
                Class.forName("com.mysql.jdbc.Driver");
            } catch (ClassNotFoundException ex) {
                throw new Exception("MySQL JDBC driver not found. Add connector/J to classpath.");
            }
        }
        // Ensure users table exists
        try (Connection c = getConnection();
                Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS users (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY," +
                    "username VARCHAR(100) UNIQUE NOT NULL," +
                    "email VARCHAR(255) UNIQUE NOT NULL," +
                    "password_hash VARCHAR(255) NOT NULL" +
                    ")");
        } catch (SQLException ex) {
            throw new Exception("Failed to initialize users table: " + ex.getMessage(), ex);
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
    }

    @Override
    public User findByUsername(String username) throws Exception {
        String q = "SELECT id, username, email, password_hash FROM users WHERE username = ?";
        try (Connection c = getConnection();
                PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("id");
                    String uname = rs.getString("username");
                    String mail = rs.getString("email");
                    String passHash = rs.getString("password_hash");
                    // Use your existing User constructors
                    return new User(id, uname, mail, passHash);
                }
            }
        } catch (SQLException ex) {
            throw new Exception("DB error in findByUsername: " + ex.getMessage(), ex);
        }
        return null;
    }

    @Override
    public User findByEmail(String email) throws Exception {
        String q = "SELECT id, username, email, password_hash FROM users WHERE email = ?";
        try (Connection c = getConnection();
                PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("id");
                    String uname = rs.getString("username");
                    String mail = rs.getString("email");
                    String passHash = rs.getString("password_hash");
                    return new User(id, uname, mail, passHash);
                }
            }
        } catch (SQLException ex) {
            throw new Exception("DB error in findByEmail: " + ex.getMessage(), ex);
        }
        return null;
    }

    @Override
    public int createUser(User user) throws Exception {
        String q = "INSERT INTO users (username, email, password_hash) VALUES (?, ?, ?)";
        try (Connection c = getConnection();
                PreparedStatement ps = c.prepareStatement(q, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPasswordHash());
            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new Exception("Creating user failed, no rows affected.");
            }
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    // set id back on user object
                    user.setId(id);
                    return id;
                }
            }
            throw new Exception("Creating user failed, no ID obtained.");
        } catch (SQLException ex) {
            if (ex.getMessage().toLowerCase().contains("duplicate") || ex.getErrorCode() == 1062) {
                throw new Exception("Duplicate entry");
            }
            throw new Exception("DB error in createUser: " + ex.getMessage(), ex);
        }
    }

    @Override
    public String createSessionToken(int userId) {
        SecureRandom rnd = new SecureRandom();
        String token = new BigInteger(130, rnd).toString(32);
        sessions.put(token, userId);
        return token;
    }

    @Override
    public Integer userIdFromToken(String token) {
        return sessions.get(token);
    }

    // ==================================================================================
    // PASSWORD UTILITIES
    // ==================================================================================
    // ------------------ PBKDF2 password utilities (no external jars)
    // ------------------
    public static String hashPassword(String password) {
        try {
            SecureRandom rnd = new SecureRandom();
            byte[] salt = new byte[16];
            rnd.nextBytes(salt);

            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 10000, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();

            String encodedSalt = Base64.getEncoder().encodeToString(salt);
            String encodedHash = Base64.getEncoder().encodeToString(hash);
            // store as salt:hash
            return encodedSalt + ":" + encodedHash;
        } catch (Exception e) {
            throw new RuntimeException("Password hashing failed", e);
        }
    }

    public static boolean checkPassword(String password, String stored) {
        try {
            if (stored == null || !stored.contains(":"))
                return false;
            String[] parts = stored.split(":");
            if (parts.length != 2)
                return false;

            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] hash = Base64.getDecoder().decode(parts[1]);

            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 10000, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] testHash = skf.generateSecret(spec).getEncoded();

            return MessageDigest.isEqual(hash, testHash);
        } catch (Exception e) {
            return false;
        }
    }

}
