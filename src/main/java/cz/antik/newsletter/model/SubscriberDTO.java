package cz.antik.newsletter.model;

import java.util.List;

public class SubscriberDTO {

    private String id;

    private String email;

    private List<String> subscribedCategories;

    public SubscriberDTO(String id, String email, List<String> subscribedCategories) {
        this.id = id;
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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }
}
