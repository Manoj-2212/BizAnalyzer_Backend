package com.example.demo.service;

import com.example.demo.dto.CreateUserRequest;
import com.example.demo.dto.UserView;
import com.example.demo.exception.BusinessException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserService {

    /** Its password comes from the ADMIN_PASSWORD setting. */
    private static final String MAIN_ADMIN = "admin";

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    public List<UserView> list() {
        return users.findAll(Sort.by("id")).stream().map(UserView::of).toList();
    }

    public UserView create(CreateUserRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new BusinessException("That username is already taken.");
        }
        if (users.existsByEmail(request.email())) {
            throw new BusinessException("That email is already in use.");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(encoder.encode(request.password()));
        user.setRole(request.role());
        user.setIsActive(true);
        return UserView.of(users.save(user));
    }

    public UserView setActive(Long id, boolean active, String currentUsername) {
        User user = find(id);
        if (!active && (user.getUsername().equals(currentUsername) || user.getUsername().equals(MAIN_ADMIN))) {
            throw new BusinessException("This account cannot be deactivated.");
        }
        user.setIsActive(active);
        return UserView.of(users.save(user));
    }

    public void setPassword(Long id, String password) {
        User user = find(id);
        if (user.getUsername().equals(MAIN_ADMIN)) {
            throw new BusinessException("Change the main admin password with ADMIN_PASSWORD on the server.");
        }
        user.setPassword(encoder.encode(password));
        users.save(user);
    }

    private User find(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
    }
}
