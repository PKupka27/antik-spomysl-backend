package cz.antik.newsletter.model.payload.request;

import java.util.Set;

public record UpdateRolesRequest(Set<String> roles) {}
