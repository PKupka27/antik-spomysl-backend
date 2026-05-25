package cz.antik.newsletter.model.payload.response;

import java.util.List;

public record UserInfoResponse(String id, String username, String email, List<String> roles) {}
