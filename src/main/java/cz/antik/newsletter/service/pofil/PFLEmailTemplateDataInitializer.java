package cz.antik.newsletter.service.pofil;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@Profile("!test")
@RequiredArgsConstructor
public class PFLEmailTemplateDataInitializer {

    private final PFLEmailTemplateServiceImpl service;

    @PostConstruct
    public void init() {
        service.initTemplates();
    }
}
