package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContactPersonDAO {

    @Id
    private String id;
    private String name;
    private String surname;
    private String email;
    private String phone;

}