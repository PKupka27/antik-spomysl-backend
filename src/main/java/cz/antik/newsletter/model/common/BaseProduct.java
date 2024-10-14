package cz.antik.newsletter.model.common;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public abstract class BaseProduct {

    @Id
    private String id;

    @TextIndexed
    private String title;

    private Double price;

    private String productImageUrl;

    private List<String> otherImagesUrl;

    private String customId;

    private String description;

    @CreatedDate
    @Field("dateCreated")
    private Instant dateCreated;

    @LastModifiedDate
    private Instant lastUpdated;

    private Instant publicated;

    private String usernameCreation;

    private String usernameUpdate;

    private String additionalInfo;
}
