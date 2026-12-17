package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.auth.LoginRequest;
import com.virtualLaboratory.dto.auth.LoginResponse;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.security.JwtService;
import com.virtualLaboratory.security.TokenBlacklistService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final CurrentUserService currentUserService;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserMapper userMapper;

    public AuthService(AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       UserRepository userRepository,
                       UserService userService,
                       CurrentUserService currentUserService,
                       TokenBlacklistService tokenBlacklistService,
                       UserMapper userMapper) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.userService = userService;
        this.currentUserService = currentUserService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = EmailReservationService.normalizeEmail(request.email());
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(normalizedEmail, request.password()));
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtService.generateToken(userDetails);
        User user = userRepository.findWithCollegeByEmailIgnoreCase(normalizedEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        UserDTO userDto = userMapper.toDto(user, userService.getBatchId(user));
        return new LoginResponse(userDto, token);
    }

    public void logout(String token) {
        tokenBlacklistService.blacklist(token);
    }

    @Transactional(readOnly = true)
    public UserDTO me() {
        User user = currentUserService.getCurrentUser();
        return userMapper.toDto(user, userService.getBatchId(user));
    }
}
