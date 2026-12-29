package cz.antik.newsletter.model.vykup.dto;

import cz.antik.newsletter.model.vykup.dao.PurchaseSeller;
import cz.antik.newsletter.model.vykup.dao.VatMode;

/** Založení konceptu; obojí volitelné. */
public record CreateDocumentRequest(PurchaseSeller seller, VatMode vatMode) {}
