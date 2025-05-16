package cz.antik.newsletter.model.common;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Document(collection = "scannerpasswords")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScannerPasswordDAO {
    @Id
    private String id;

    private String password;

    @CreatedDate
    @Field("dateCreated")
    private Instant dateCreated;
}