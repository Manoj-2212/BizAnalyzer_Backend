package com.example.demo.dto;

import com.example.demo.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
    @NotNull(message = "Username is required")
    @Pattern(regexp = "[A-Za-z0-9._-]{3,50}",
        message = "Username needs 3 to 50 letters, numbers, dots, dashes or underscores")
    String username,

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    String email,

    @NotNull(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password needs 8 to 72 characters")
    String password,

    @NotNull(message = "Role is required")
    User.Role role
) {}
