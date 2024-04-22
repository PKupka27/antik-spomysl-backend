package cz.antik.newsletter.model;

public class Registration {

    private String id;
    private String message;

    private RegistrationStatus status = RegistrationStatus.NEW;

    private ContactPerson contactPerson;

    private Company company;

    private String password;

    public Registration() {
    }

    public Registration(String id, String message, RegistrationStatus status, ContactPerson contactPerson, Company company, String password) {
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

    public ContactPerson getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(ContactPerson contactPerson) {
        this.contactPerson = contactPerson;
    }

    public Company getCompany() {
        return company;
    }

    public void setCompany(Company company) {
        this.company = company;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
