package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

import java.util.List;

public class SubscriberDAO {

    @Id
    private String id;

    private String email;

    private List<String> subscribedCategories;

    public SubscriberDAO(String id, String email) {
        this.id = id;
        this.email = email;
    }

    public SubscriberDAO(String id, String email, List<String> subscribedCategories) {
        this.id = id;
        this.email = email;
        this.subscribedCategories = subscribedCategories;
    }

    public SubscriberDAO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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
