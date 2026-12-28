package com.krikbuzz.auth;

import com.krikbuzz.common.ApiException;
import com.krikbuzz.domain.RateLimiter;
import com.krikbuzz.domain.Security;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class AuthService implements ApplicationRunner {

    public record User(long id, String email, String name, String role) {}

    private final JdbcClient db;
    private final Security security;
    private final RateLimiter logins = new RateLimiter(10, 60_000, System::currentTimeMillis);
    private final String adminEmail;
    private final String adminPassword;

    public AuthService(JdbcClient db, @Value("${app.token-secret}") String secret,
                       @Value("${app.admin.email}") String adminEmail,
                       @Value("${app.admin.password}") String adminPassword) {
        this.db = db;
        this.security = new Security(secret);
        this.adminEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail.isBlank() || adminPassword.length() < 8) return;
        db.sql("INSERT IGNORE INTO users(email,name,password_hash,role) VALUES(?,?,?,'admin')")
                .params(adminEmail, "Admin", Security.hashPassword(adminPassword)).update();
    }

    public Map<String, Object> signup(String email, String password, String name) {
        if (email == null || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 190)
            throw new ApiException(400, "Enter a valid email address");
        if (password == null || password.length() < 6 || password.length() > 100)
            throw new ApiException(400, "Password must be 6 to 100 characters");
        if (name == null || name.isBlank() || name.trim().length() > 60)
            throw new ApiException(400, "Name must be 1 to 60 characters");
        String e = email.toLowerCase(Locale.ROOT);
        try {
            // Signup can only ever create fans; admins come from server configuration.
            db.sql("INSERT INTO users(email,name,password_hash,role) VALUES(?,?,?,'fan')")
                    .params(e, name.trim(), Security.hashPassword(password)).update();
        } catch (DuplicateKeyException dup) {
            throw new ApiException(409, "That email is already registered");
        }
        return session(db.sql("SELECT id,email,name,role FROM users WHERE email=?").param(e).query(User.class).single());
    }

    public Map<String, Object> login(String email, String password) {
        if (email == null || password == null) throw new ApiException(400, "Email and password are required");
        String e = email.toLowerCase(Locale.ROOT);
        if (!logins.tryAcquire(e)) throw new ApiException(429, "Too many attempts. Wait a minute.");
        var row = db.sql("SELECT id,email,name,role,password_hash FROM users WHERE email=?").param(e)
                .query().listOfRows().stream().findFirst().orElse(null);
        if (row == null || !Security.verifyPassword(password, (String) row.get("password_hash")))
            throw new ApiException(401, "Wrong email or password");
        return session(new User(((Number) row.get("id")).longValue(), e, (String) row.get("name"), (String) row.get("role")));
    }

    private Map<String, Object> session(User user) {
        long expires = System.currentTimeMillis() + Duration.ofDays(7).toMillis();
        return Map.of("token", security.issue(user.id(), user.role(), expires), "user", user);
    }

    /** Reads the user from the database so a changed role or deleted account takes effect at once. */
    public User require(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer "))
            throw new ApiException(401, "Log in first");
        var claims = security.verify(authorization.substring(7), System.currentTimeMillis())
                .orElseThrow(() -> new ApiException(401, "Session expired. Log in again."));
        return db.sql("SELECT id,email,name,role FROM users WHERE id=?").param(claims.userId())
                .query(User.class).optional().orElseThrow(() -> new ApiException(401, "Unknown user"));
    }

    public User requireAdmin(String authorization) {
        User user = require(authorization);
        if (!"admin".equals(user.role())) throw new ApiException(403, "Admins only");
        return user;
    }
}
