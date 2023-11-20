package cz.antik.newsletter.controller;

import cz.antik.newsletter.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.configuration.JwtUtils;
import cz.antik.newsletter.exception.TokenRefreshException;
import cz.antik.newsletter.model.ERole;
import cz.antik.newsletter.model.RefreshToken;
import cz.antik.newsletter.model.Role;
import cz.antik.newsletter.model.User;
import cz.antik.newsletter.payload.request.LoginRequest;
import cz.antik.newsletter.payload.request.SignupRequest;
import cz.antik.newsletter.payload.request.TokenRefreshRequest;
import cz.antik.newsletter.payload.response.JwtResponse;
import cz.antik.newsletter.payload.response.MessageResponse;
import cz.antik.newsletter.payload.response.TokenRefreshResponse;
import cz.antik.newsletter.repository.RoleRepository;
import cz.antik.newsletter.repository.UserRepository;
import cz.antik.newsletter.model.UserDetailsImpl;
import cz.antik.newsletter.service.RefreshTokenService;

import jakarta.validation.Valid;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/auth")
public class AuthController extends BaseController {

    private final AuthService authService;

    @Autowired
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signin")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        return authService.authenticateUser(loginRequest);
    }

    @PostMapping("/refreshtoken")
    public ResponseEntity<?> refreshtoken(@Valid @RequestBody TokenRefreshRequest request) {
       return authService.refreshtoken(request);
    }

    @PostMapping("/signup")
    public ResponseEntity<?> registerUser(@Valid @RequestBody SignupRequest signUpRequest) {
        return authService.registerUser(signUpRequest);
    }
}
