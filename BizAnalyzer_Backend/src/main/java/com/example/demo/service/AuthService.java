package com.example.demo.service;

import com.example.demo.dto.AuthRequest;
import com.example.demo.dto.LoginResponse;
import com.example.demo.exception.BusinessException;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    public LoginResponse login(AuthRequest request) {
        Authentication authentication = authenticationManager
            .authenticate(
                new UsernamePasswordAuthenticationToken(
                    request.getUsername(),
                    request.getPassword()
                )
            );

        User user = userRepository
            .findByUsername(request.getUsername())
            .orElseThrow(() ->
                new BusinessException("User not found"));

        String token = jwtUtil.generateToken(
            user.getUsername(),
            user.getRole().name()
        );

        return new LoginResponse(
            token,
            user.getUsername(),
            user.getRole().name(),
            "Login successful"
        );
    }
}
