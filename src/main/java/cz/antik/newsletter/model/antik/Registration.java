package cz.antik.newsletter.model.antik;

import cz.antik.newsletter.model.Company;
import cz.antik.newsletter.model.ContactPerson;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Registration {

    private String id;
    private String message;

    private RegistrationStatus status = RegistrationStatus.NEW;

    private ContactPerson contactPerson;

    private Company company;

    private String password;

}