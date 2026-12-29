package cz.antik.newsletter.model.vykup.dto;

import java.util.List;

public record PurchaseDocumentPageDTO(List<PurchaseDocumentDTO> items, long total) {}
