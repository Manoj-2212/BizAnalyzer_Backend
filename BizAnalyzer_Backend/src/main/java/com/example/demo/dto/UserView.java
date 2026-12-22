package com.example.demo.dto;

import com.example.demo.model.User;
import java.time.LocalDateTime;

public record UserView(Long id, String username, String email, String role,
                       boolean active, LocalDateTime createdAt) {

    public static UserView of(User user) {
        return new UserView(user.getId(), user.getUsername(), user.getEmail(),
            user.getRole().name(), !Boolean.FALSE.equals(user.getIsActive()), user.getCreatedAt());
    }
}
