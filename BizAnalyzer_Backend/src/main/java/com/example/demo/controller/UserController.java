package com.example.demo.controller;

import com.example.demo.dto.CreateUserRequest;
import com.example.demo.dto.PasswordRequest;
import com.example.demo.dto.UserView;
import com.example.demo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Admin only: SecurityConfig restricts /api/admin/** to the ADMIN role. */
@RestController
@RequestMapping("/api/admin/users")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public List<UserView> list() {
        return users.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserView create(@Valid @RequestBody CreateUserRequest request) {
        return users.create(request);
    }

    @PatchMapping("/{id}/active")
    public UserView setActive(@PathVariable Long id, @RequestParam boolean value, Authentication auth) {
        return users.setActive(id, value, auth.getName());
    }

    @PatchMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setPassword(@PathVariable Long id, @Valid @RequestBody PasswordRequest request) {
        users.setPassword(id, request.password());
    }
}
