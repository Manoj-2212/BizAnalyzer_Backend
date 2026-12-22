package com.example.demo.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasswordRequest(
    @NotNull(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password needs 8 to 72 characters")
    String password
) {}
