package Bank;

public class User {
    private int id;
    private String username;
    private String email;
    private String passwordHash;

    public User(int id, String username, String email, String passwordHash) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public User(String username, String email, String passwordHash) {
        this(0, username, email, passwordHash);
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public void setId(int id) { this.id = id; }
}
