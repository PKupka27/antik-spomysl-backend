package cz.antik.newsletter.model;

import java.util.List;

public class SubscriberDTO {

    private String email;

    private List<String> subscribedCategories;

    public SubscriberDTO(String email, List<String> subscribedCategories) {
        this.email = email;
        this.subscribedCategories = subscribedCategories;
    }

    public SubscriberDTO() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public List<String> getSubscribedCategories() {
        return subscribedCategories;
    }

    public void setSubscribedCategories(List<String> subscribedCategories) {
        this.subscribedCategories = subscribedCategories;
    }
}
