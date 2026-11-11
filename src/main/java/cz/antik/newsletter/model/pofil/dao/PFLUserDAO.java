package cz.antik.newsletter.model.pofil.dao;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "pflUsers")
public class PFLUserDAO {

    @Id
    private Integer id;

    private Integer userId;
    private String name;
    private String company;
    private String street;
    private String city;
    private String zip;
    private String countryCode;
    private String country;
    private String language;
    private String currency;

    private String deliveryName;
    private String deliveryStreet;
    private String deliveryCity;
    private String deliveryZip;
    private String deliveryCountryCode;
    private String deliveryCountry;

    @Indexed(unique = true)
    private String email;

    private String phone;

    private String registeredAt;
    private String activatedAt;
    private String lastLoginAt;
    private Integer loginCount;
    private String discount;

    @Indexed(unique = true, sparse = true)
    private String confirmationToken;

    /** Epoch-second timestamp of when the confirmation email was successfully sent; null = not yet sent. */
    private Long confirmationSentAt;

    /** Epoch-second timestamp of when the new-site announcement email was successfully sent; null = not yet sent. */
    private Long announcementSentAt;

    /**
     * BCrypt-hashed customer password. Never serialised to JSON or included in DTOs.
     * Null for users who have no password set.
     */
    @JsonIgnore
    private String password;

    /** Short-lived token for password reset; null when no reset is pending. Single-use. */
    @Indexed(unique = true, sparse = true)
    @JsonIgnore
    private String passwordResetToken;

    /** Epoch-second when passwordResetToken expires. */
    @JsonIgnore
    private Long passwordResetExpiresAt;

    /**
     * Monotonically incrementing counter embedded in the pofil_auth JWT as the {@code tv} claim.
     * Incremented on logout and password reset to invalidate existing sessions.
     * Null in legacy documents is treated as 0.
     */
    @JsonIgnore
    private Long tokenVersion;

    /**
     * True when SES has reported a hard bounce or complaint for this address.
     * Never cleared automatically — requires manual intervention.
     * Null/false means the address is considered deliverable.
     */
    private Boolean emailBounced;

    /** Epoch-second timestamp of when the bounce or complaint was first recorded. */
    private Long emailBouncedAt;

    /**
     * Category of the bounce event: {@code "hard"} or {@code "complaint"}.
     * Null when {@code emailBounced} is false/null.
     */
    private String emailBounceType;
}
