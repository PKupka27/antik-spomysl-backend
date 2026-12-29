package cz.antik.newsletter.model.vykup.dto;

import cz.antik.newsletter.model.vykup.dao.ItemMode;

/** Přidání / úprava položky (PUT = úplná náhrada editovatelných polí). */
public record ItemRequest(
    String name,
    String description,
    Integer quantity,
    Long price,
    ItemMode mode,
    Integer approxQuantity,
    Boolean aiSuggested
) {}
