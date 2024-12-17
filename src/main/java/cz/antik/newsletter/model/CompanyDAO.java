package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDAO {

    @Id
    private String id;
    private String ico;
    private String companyName;
    private String projectName;

}