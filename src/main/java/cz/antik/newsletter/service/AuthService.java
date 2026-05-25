package cz.antik.newsletter.service;

import cz.antik.newsletter.model.common.ERole;
import cz.antik.newsletter.model.common.User;
import cz.antik.newsletter.model.payload.request.LoginRequest;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.model.payload.request.TokenRefreshRequest;
import cz.antik.newsletter.model.payload.response.JwtResponse;
import cz.antik.newsletter.model.payload.response.MessageResponse;
import cz.antik.newsletter.model.payload.response.TokenRefreshResponse;

import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {

    MessageResponse registerUser(SignupRequest signupRequest);

    TokenRefreshResponse refreshtoken(TokenRefreshRequest request);

    JwtResponse authenticateUser(LoginRequest loginRequest);

    User addRoleToUser(String username, ERole role);

    MessageResponse logoutUser(HttpServletResponse response);

}
