package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "registrations")
public class RegistrationDAO {

    @Id
    private String id;
    private String message;

    private RegistrationStatus status = RegistrationStatus.NEW;

    private ContactPersonDAO contactPerson;

    private CompanyDAO company;

    private String password;


    public RegistrationDAO() {
    }

    public RegistrationDAO(String id, String message, RegistrationStatus status, ContactPersonDAO contactPerson, CompanyDAO company, String password) {
        this.id = id;
        this.message = message;
        this.status = status;
        this.contactPerson = contactPerson;
        this.company = company;
        this.password = password;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    public void setStatus(RegistrationStatus status) {
        this.status = status;
    }

    public ContactPersonDAO getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(ContactPersonDAO contactPerson) {
        this.contactPerson = contactPerson;
    }

    public CompanyDAO getCompany() {
        return company;
    }

    public void setCompany(CompanyDAO company) {
        this.company = company;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
