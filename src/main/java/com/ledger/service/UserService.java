package com.ledger.service;

import com.ledger.entity.Role;
import com.ledger.entity.User;
import com.ledger.repository.UserRepository;
import com.ledger.security.JwtService;
import com.ledger.soap.Payload.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,30}$");

    private final UserRepository repo;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public UserService(UserRepository repo, PasswordEncoder encoder, JwtService jwt) {
        this.repo = repo;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public SignupResponse signup(SignupRequest r) {
        SignupResponse res = new SignupResponse();
        String error = validate(r);
        if (error != null) return fail(res, error);

        if (repo.existsByUsername(r.username.trim())) return fail(res, "Username already taken");
        if (repo.existsByEmail(r.email.trim().toLowerCase())) return fail(res, "Email already registered");

        User u = new User();
        u.setFullName(r.fullName.trim());
        u.setUsername(r.username.trim());
        u.setEmail(r.email.trim().toLowerCase());
        u.setPassword(encoder.encode(r.password));
        u.setRole(Role.USER);              // signup can NEVER create an admin
        repo.save(u);

        res.success = true;
        res.message = "Account created successfully. Please login.";
        return res;
    }

    public LoginResponse login(LoginRequest r) {
        LoginResponse res = new LoginResponse();
        if (r.username == null || r.password == null) {
            res.message = "Username and password are required";
            return res;
        }
        User u = repo.findByUsername(r.username.trim()).orElse(null);
        if (u == null || !u.isEnabled() || !encoder.matches(r.password, u.getPassword())) {
            res.message = "Invalid username or password";   // same message on purpose
            return res;
        }
        res.success = true;
        res.message = "Login successful";
        res.token = jwt.generateToken(u.getUsername(), u.getRole().name());
        res.username = u.getUsername();
        res.fullName = u.getFullName();
        res.role = u.getRole().name();
        return res;
    }

    public GetProfileResponse profile(String username) {
        GetProfileResponse res = new GetProfileResponse();
        User u = repo.findByUsername(username).orElse(null);
        if (u == null) { res.message = "User not found"; return res; }
        res.success = true;
        res.message = "OK";
        res.user = toInfo(u);
        return res;
    }

    public GetAllUsersResponse allUsers() {
        GetAllUsersResponse res = new GetAllUsersResponse();
        repo.findAll().forEach(u -> res.user.add(toInfo(u)));
        res.success = true;
        res.message = "OK";
        return res;
    }

    private UserInfo toInfo(User u) {
        UserInfo i = new UserInfo();
        i.id = u.getId();
        i.fullName = u.getFullName();
        i.username = u.getUsername();
        i.email = u.getEmail();
        i.role = u.getRole().name();
        i.createdAt = String.valueOf(u.getCreatedAt());
        return i;
    }

    private String validate(SignupRequest r) {
        if (r.fullName == null || r.fullName.isBlank()) return "Full name is required";
        if (r.username == null || !USERNAME.matcher(r.username.trim()).matches())
            return "Username must be 3-30 characters (letters, digits, underscore)";
        if (r.email == null || !EMAIL.matcher(r.email.trim()).matches()) return "Invalid email";
        if (r.password == null || r.password.length() < 6) return "Password must be at least 6 characters";
        return null;
    }

    private SignupResponse fail(SignupResponse res, String msg) {
        res.success = false;
        res.message = msg;
        return res;
    }
}