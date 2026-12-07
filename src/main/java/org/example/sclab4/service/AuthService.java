package org.example.sclab4.service;

import java.util.List;
import org.example.sclab4.dto.LoginRequest;
import org.example.sclab4.dto.LoginResponse;
import org.example.sclab4.dto.RegisterRequest;
import org.example.sclab4.dto.UserDto;
import org.example.sclab4.entity.UserEntity;
import org.example.sclab4.exception.BusinessException;
import org.example.sclab4.exception.UnauthorizedException;
import org.example.sclab4.repository.UserRepository;
import org.example.sclab4.security.JwtService;
import org.example.sclab4.security.PasswordService;
import org.example.sclab4.validation.DtoValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordService passwordService;
    private final JwtService jwtService;
    private final DtoValidator dtoValidator;

    public AuthService(
            UserRepository userRepository,
            PasswordService passwordService,
            JwtService jwtService,
            DtoValidator dtoValidator
    ) {
        this.userRepository = userRepository;
        this.passwordService = passwordService;
        this.jwtService = jwtService;
        this.dtoValidator = dtoValidator;
    }

    @Transactional
    public UserDto register(RegisterRequest request) {
        dtoValidator.validate(request);
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("username_taken", "Username is already registered");
        }
        String hash = passwordService.hashPassword(request.password());
        UserEntity saved = userRepository.save(new UserEntity(
                request.name().trim(),
                username,
                hash,
                "user"
        ));
        return new UserDto(saved.getId(), saved.getUsername(), saved.getName(), saved.getRole());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        dtoValidator.validate(request);
        UserEntity user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new UnauthorizedException("Invalid username or password"));
        if (!passwordService.verifyPassword(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid username or password");
        }
        List<String> roles = List.of(user.getRole());
        String token = jwtService.generateAccessToken(user.getId(), user.getUsername(), roles);
        return new LoginResponse(token, "Bearer", user.getId(), user.getUsername(), roles);
    }
}
