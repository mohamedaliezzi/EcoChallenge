package com.ecochallenge.service;
import com.ecochallenge.dto.request.*;
import com.ecochallenge.dto.response.*;
import com.ecochallenge.exception.*;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.UserRepository;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final UserService userService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, TokenService tokenService, UserService userService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.userService = userService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req){
        if(userRepository.findByEmail(req.getEmail()).isPresent()) throw new BadRequestException("Email already in use");
        User u = new User();
        u.setFullName(req.getFullName().trim());
        u.setEmail(req.getEmail().trim().toLowerCase());
        u.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        u.setCity(req.getCity());
        u.setEnabled(true);
        Long id;
        try {
            id = userRepository.create(u);
            userRepository.addRole(id, "PARTICIPANT");
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new BadRequestException("Email already in use");
        }
        u.setId(id);
        return tokenService.issueTokens(u);
    }

    public AuthResponse login(LoginRequest req){
        try {
            Authentication auth = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(req.getEmail().trim().toLowerCase(), req.getPassword()));
        } catch (BadCredentialsException e) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        User u = userRepository.findByEmail(req.getEmail().trim().toLowerCase()).orElseThrow(() -> new NotFoundException("User not found"));
        return tokenService.issueTokens(u);
    }
}
