package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

public class CompanyDAO {

    @Id
    private String id;
    private String ico;
    private String companyName;
    private String projectName;

    public CompanyDAO() {
    }

    public CompanyDAO(String id, String ico, String companyName, String projectName) {
        this.id = id;
        this.ico = ico;
        this.companyName = companyName;
        this.projectName = projectName;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getIco() {
        return ico;
    }

    public void setIco(String ico) {
        this.ico = ico;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }
}
