package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import cz.antik.newsletter.model.CompanyDAO;
import cz.antik.newsletter.model.ContactPersonDAO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Document(collection = "registrations")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationDAO {

    @Id
    private String id;
    private String message;

    private RegistrationStatus status = RegistrationStatus.NEW;

    private ContactPersonDAO contactPerson;

    private CompanyDAO company;

    private String password;
}