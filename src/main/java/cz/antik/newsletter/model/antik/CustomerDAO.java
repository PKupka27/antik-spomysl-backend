package cz.antik.newsletter.model.antik;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CustomerDAO {

    @Id
    private String id;

    private String name;
    private String surname;
    private String email;
    private String phone;
    private String note;
}