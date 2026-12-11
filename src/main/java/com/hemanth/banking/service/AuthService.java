package com.hemanth.banking.service;

import com.hemanth.banking.dto.AuthResponse;
import com.hemanth.banking.dto.LoginRequest;
import com.hemanth.banking.dto.RegisterRequest;
import com.hemanth.banking.entity.Role;
import com.hemanth.banking.entity.User;
import com.hemanth.banking.exception.DuplicateEmailException;
import com.hemanth.banking.repository.UserRepository;
import com.hemanth.banking.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, UserDetailsService userDetailsService,
                       JwtService jwtService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    /** Registers a new customer and logs them in straight away. */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }
        User user = new User(request.fullName(), email, passwordEncoder.encode(request.password()), Role.CUSTOMER);
        userRepository.save(user);
        auditService.recordSuccess(email, "REGISTER", "New customer registered");
        return issueToken(email);
    }

    /** Checks the password (BCrypt) and returns a JWT. Wrong credentials raise BadCredentialsException. */
    public AuthResponse login(LoginRequest request) {
        String email = request.email().toLowerCase();
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        return issueToken(email);
    }

    private AuthResponse issueToken(String email) {
        UserDetails user = userDetailsService.loadUserByUsername(email);
        String role = user.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        return new AuthResponse(jwtService.generateToken(user), email, role);
    }
}
