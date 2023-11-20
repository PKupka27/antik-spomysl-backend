package cz.antik.newsletter.service;

import cz.antik.newsletter.payload.request.LoginRequest;
import cz.antik.newsletter.payload.request.SignupRequest;
import cz.antik.newsletter.payload.request.TokenRefreshRequest;
import org.springframework.http.ResponseEntity;

public interface AuthService {

    ResponseEntity registerUser(SignupRequest signupRequest);

    ResponseEntity<?> refreshtoken(TokenRefreshRequest request);

    ResponseEntity<?> authenticateUser(LoginRequest loginRequest);
}
