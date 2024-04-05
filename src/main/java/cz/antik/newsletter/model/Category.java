package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;

import java.util.ArrayList;
import java.util.List;

public class Category {
    @Id
    private String id;
    private String parentId;
    private String title;
    private String className;

    @DBRef
    private List<Category> subcategories = new ArrayList<>();

    public Category(String title) {
        this.title = title;
    }

    public Category(String parentId, String title, String className, List<Category> subcategories) {
        this.parentId = parentId;
        this.title = title;
        this.className = className;
        this.subcategories = subcategories;
    }

    public Category() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public List<Category> getSubcategories() {
        return subcategories;
    }

    public void setSubcategories(List<Category> subcategories) {
        this.subcategories = subcategories;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }
}
