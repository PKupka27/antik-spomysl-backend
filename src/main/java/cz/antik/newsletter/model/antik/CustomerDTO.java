package cz.antik.newsletter.model.antik;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CustomerDTO {
    private String id;

    private String name;
    private String surname;
    private String email;
    private String phone;
}