package com.socialorbit.service;

import com.socialorbit.dto.AuthResponse;
import com.socialorbit.dto.LoginRequest;
import com.socialorbit.dto.RegisterRequest;
import com.socialorbit.dto.UserDto;
import com.socialorbit.entity.User;
import com.socialorbit.exception.ConflictException;
import com.socialorbit.exception.ResourceNotFoundException;
import com.socialorbit.repository.UserRepository;
import com.socialorbit.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        String encodedPassword = passwordEncoder.encode(request.password().trim());
        User user = new User(normalizedEmail, encodedPassword, request.fullName().trim(), "USER");
        User savedUser = userRepository.save(user);

        String token = generateTokenForUser(savedUser);
        return new AuthResponse(token, UserDto.fromEntity(savedUser));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password().trim(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        String token = generateTokenForUser(user);
        return new AuthResponse(token, UserDto.fromEntity(user));
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserDto.fromEntity(user);
    }

    private String generateTokenForUser(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", user.getId());
        claims.put("fullName", user.getFullName());
        claims.put("role", user.getRole());
        return jwtService.generateToken(user.getEmail(), claims);
    }
}
