package cctv_backend.demo.service;

import cctv_backend.demo.dto.RegisterRequest;
import cctv_backend.demo.entity.User;
import cctv_backend.demo.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@\"]+@[^\\s@\"]+\\.[^\\s@\"]+$");

    private final UserRepository repository;
    private final PasswordEncoder encoder;

    public UserService(UserRepository repository, PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    public User register(RegisterRequest req) {
        if (req == null || isBlank(req.name()) || isBlank(req.email()) || isBlank(req.phone()) || isBlank(req.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All fields are required.");
        }
        String email = req.email().trim().toLowerCase();
        if (!EMAIL.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid e-mail address.");
        }
        if (req.password().length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        if (repository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This e-mail is already registered.");
        }
        User user = new User();
        user.setName(req.name().trim());
        user.setEmail(email);
        user.setPhone(req.phone().trim());
        user.setPassword(encoder.encode(req.password()));
        return repository.save(user);
    }

    public Optional<User> authenticate(String email, String password) {
        if (isBlank(email) || isBlank(password)) {
            return Optional.empty();
        }
        return repository.findByEmail(email.trim().toLowerCase())
                .filter(u -> encoder.matches(password, u.getPassword()));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
