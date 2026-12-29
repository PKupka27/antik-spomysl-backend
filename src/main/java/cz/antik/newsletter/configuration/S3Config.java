package cz.antik.newsletter.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class S3Config {

    /**
     * Presigner podepisuje credentials z výchozího řetězce (na EC2 role instance přes IMDS).
     * Žádné klíče v konfiguraci.
     */
    @Bean(destroyMethod = "close")
    public S3Presigner s3Presigner(S3Properties props) {
        return S3Presigner.builder()
                          .region(Region.of(props.region()))
                          .credentialsProvider(DefaultCredentialsProvider.builder().build())
                          .build();
    }
}
