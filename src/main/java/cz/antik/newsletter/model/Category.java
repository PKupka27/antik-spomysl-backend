package cz.antik.newsletter.model;

import java.util.List;

public class Category {
    private String title;

    private List<String> subcategories;

    public Category(String title) {
        this.title = title;
    }

    public Category() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public List<String> getSubcategories() {
        return subcategories;
    }

    public void setSubcategories(List<String> subcategories) {
        this.subcategories = subcategories;
    }
}
