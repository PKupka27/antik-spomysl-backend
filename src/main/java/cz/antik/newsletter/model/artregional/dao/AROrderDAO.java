package cz.antik.newsletter.model.artregional.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Document(collection = "arorders")
public class AROrderDAO {

    @Id
    private String id;

    @DBRef
    private List<ARProductDAO> productDAOS = new ArrayList<>();
}