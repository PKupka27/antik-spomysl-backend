package cz.antik.newsletter.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContactPerson {

    private String id;
    private String name;
    private String surname;
    private String email;
    private String phone;
}