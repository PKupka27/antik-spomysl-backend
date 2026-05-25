package cz.antik.newsletter.model.payload.response;

public record TokenRefreshResponse(String accessToken, String refreshToken, String tokenType) {}
