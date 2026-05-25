package cz.antik.newsletter.model.antik;

import java.util.List;

public record SubscriberDTO(String id, String email, List<String> subscribedCategories) {}
