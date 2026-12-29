package cz.antik.newsletter.model.vykup.dto;

import cz.antik.newsletter.model.vykup.dao.SignatureType;

public record SignaturePresignRequest(SignatureType type, String contentType) {}
