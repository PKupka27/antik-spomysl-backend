package cz.antik.newsletter.model;

public class CustomIdResponse {
    String customId;

    public CustomIdResponse(String customId) {
        this.customId = customId;
    }

    public CustomIdResponse() {
    }

    public String getCustomId() {
        return customId;
    }

    public void setCustomId(String customId) {
        this.customId = customId;
    }
}
