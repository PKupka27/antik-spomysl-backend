package cz.antik.newsletter.model.vykup.dto;

import cz.antik.newsletter.model.vykup.dao.PurchaseSeller;
import cz.antik.newsletter.model.vykup.dao.VatMode;

/** Úprava hlavičky (PUT = úplná náhrada seller, vatMode, payment.method, payment.bankAccount). */
public record UpdateDocumentRequest(PurchaseSeller seller, VatMode vatMode, PaymentInput payment) {}
