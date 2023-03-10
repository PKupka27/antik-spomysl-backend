package cz.antik.newsletter.model;

public class SubscriberDTO {

    private String email;

    public SubscriberDTO(String email) {
        this.email = email;
    }

    public SubscriberDTO() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
