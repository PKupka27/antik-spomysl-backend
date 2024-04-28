package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

public class TextEditorDAO {

    @Id
    private String id;

    private String key;

    private String content;

    public TextEditorDAO(String id, String key, String content) {
        this.id = id;
        this.key = key;
        this.content = content;
    }

    public TextEditorDAO() {
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }
}
