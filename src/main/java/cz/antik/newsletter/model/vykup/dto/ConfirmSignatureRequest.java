package cz.antik.newsletter.model.vykup.dto;

import cz.antik.newsletter.model.vykup.dao.SignatureType;

public record ConfirmSignatureRequest(SignatureType type, String s3Key) {}
