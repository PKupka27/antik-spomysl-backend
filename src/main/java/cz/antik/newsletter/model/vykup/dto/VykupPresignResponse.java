package cz.antik.newsletter.model.vykup.dto;

import java.util.Map;

/** Presigned PUT: klient pošle PUT na uploadUrl s hlavičkami headers. */
public record VykupPresignResponse(String uploadUrl, String key, Map<String, String> headers) {}
