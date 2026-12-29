package cz.antik.newsletter.model.vykup.dto;

import cz.antik.newsletter.model.vykup.dao.PaymentMethod;

/** Platba zadávaná klientem; totalAmount počítá server. */
public record PaymentInput(PaymentMethod method, String bankAccount) {}
