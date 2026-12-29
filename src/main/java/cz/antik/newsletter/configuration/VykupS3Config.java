package cz.antik.newsletter.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * S3 klienti pro privátní archiv výkupů (vlastní region, nezávislý na {@link S3Config}).
 *
 * <p>{@code defaultCandidate = false}: beany se neinjektují podle typu, jen přes
 * {@code @Qualifier} – jinak by stávající injekce {@code S3Presigner} (UploadPresignService)
 * přestala být jednoznačná.
 */
@Configuration
public class VykupS3Config {

    public static final String PRESIGNER = "vykupS3Presigner";
    public static final String CLIENT = "vykupS3Client";

    @Bean(name = PRESIGNER, destroyMethod = "close", defaultCandidate = false)
    public S3Presigner vykupS3Presigner(AppVykupProperties props) {
        return S3Presigner.builder()
                          .region(Region.of(props.photoRegion()))
                          .credentialsProvider(DefaultCredentialsProvider.builder().build())
                          .build();
    }

    @Bean(name = CLIENT, destroyMethod = "close", defaultCandidate = false)
    public S3Client vykupS3Client(AppVykupProperties props) {
        return S3Client.builder()
                       .region(Region.of(props.photoRegion()))
                       .credentialsProvider(DefaultCredentialsProvider.builder().build())
                       .build();
    }
}
