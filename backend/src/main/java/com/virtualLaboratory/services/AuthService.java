package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.auth.LoginRequest;
import com.virtualLaboratory.dto.auth.LoginResponse;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.AccountStatusAuthException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.security.JwtService;
import com.virtualLaboratory.security.TokenBlacklistService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final CurrentUserService currentUserService;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserMapper userMapper;

    public AuthService(AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       UserRepository userRepository,
                       DeanAppointmentRepository deanAppointmentRepository,
                       PasswordEncoder passwordEncoder,
                       UserService userService,
                       CurrentUserService currentUserService,
                       TokenBlacklistService tokenBlacklistService,
                       UserMapper userMapper) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.userService = userService;
        this.currentUserService = currentUserService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = EmailReservationService.normalizeEmail(request.email());
        User existingUser = normalizedEmail == null || normalizedEmail.isEmpty()
            ? null
            : userRepository.findWithCollegeByEmailIgnoreCase(normalizedEmail).orElse(null);

        // Verify password hash before disclosing non-active account or suspended college states.
        if (existingUser == null || !passwordEncoder.matches(request.password(), existingUser.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        if (existingUser.getAccountStatus() == User.AccountStatus.PENDING_APPROVAL) {
            throw new AccountStatusAuthException(
                "ACCOUNT_PENDING_APPROVAL",
                "Your account is pending Dean approval.",
                null
            );
        }
        if (existingUser.getAccountStatus() == User.AccountStatus.REJECTED) {
            throw new AccountStatusAuthException(
                "ACCOUNT_REJECTED",
                "Your registration request was rejected.",
                existingUser.getRejectionReason()
            );
        }
        if (existingUser.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new AccountStatusAuthException(
                "ACCOUNT_INACTIVE",
                "Your account is currently inactive. Contact your Dean.",
                null
            );
        }
        if (existingUser.getRole() != User.Role.GLOBAL_ADMIN) {
            College college = existingUser.getCollege();
            if (college == null || college.getStatus() != College.Status.ACTIVE) {
                throw new AccountStatusAuthException(
                    "COLLEGE_SUSPENDED",
                    "Your institution is currently suspended.",
                    null
                );
            }
            if (existingUser.getRole() == User.Role.DEAN
                && !deanAppointmentRepository.existsByCollegeIdAndUserIdAndActiveTrue(college.getId(), existingUser.getId())) {
                throw new AccountStatusAuthException(
                    "NO_ACTIVE_DEAN_APPOINTMENT",
                    "No active Dean appointment found for this account.",
                    null
                );
            }
        }

        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(normalizedEmail, request.password()));
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtService.generateToken(userDetails);
        User user = userRepository.findWithCollegeByEmailIgnoreCase(normalizedEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        UserDTO userDto = userService.toDto(user);
        return new LoginResponse(userDto, token);
    }

    public void logout(String token) {
        tokenBlacklistService.blacklist(token);
    }

    @Transactional(readOnly = true)
    public UserDTO me() {
        User user = currentUserService.getCurrentUser();
        return userService.toDto(user);
    }
}
