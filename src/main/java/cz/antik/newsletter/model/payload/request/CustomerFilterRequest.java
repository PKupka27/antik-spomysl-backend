package cz.antik.newsletter.model.payload.request;

import java.util.List;

import lombok.Data;

@Data
public class CustomerFilterRequest {
    // fulltext — hledá v email, jméně, příjmení, telefonu
    private String q;

    // sorting — e.g. ["surname","email"] + ["asc","desc"]
    private List<String> sortFields;
    private List<String> sortDirections;
}
