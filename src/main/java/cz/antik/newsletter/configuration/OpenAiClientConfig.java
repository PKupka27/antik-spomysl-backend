package cz.antik.newsletter.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import cz.antik.newsletter.client.OpenAiClient;

@Configuration
public class OpenAiClientConfig {

    @Bean
    OpenAiClient openAiClient(OpenAiProperties openAiProperties) {
        RestClient restClient = RestClient.builder()
            .baseUrl(openAiProperties.url())
            .defaultHeader("Authorization", "Bearer " + openAiProperties.key())
            .defaultHeader("Content-Type", "application/json")
            .build();

        return HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(restClient))
            .build()
            .createClient(OpenAiClient.class);
    }
}
