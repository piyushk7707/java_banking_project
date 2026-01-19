package Bank;

public interface AuthService {
    User findByUsername(String username) throws Exception;
    User findByEmail(String email) throws Exception;
    int createUser(User user) throws Exception;
    String createSessionToken(int userId);
    Integer userIdFromToken(String token);
}
