package cz.antik.newsletter.controller.antik;


import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;

import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/configurations")
@RequiredArgsConstructor
public class ConfigurationController extends BaseController {

    private final ConfigurationService configurationService;

    @PostMapping
    public ConfigurationDTO saveConfiguration(@RequestBody ConfigurationDTO configurationDTO) throws MessagingException {
        return configurationService.saveConfiguration(configurationDTO);
    }

    @GetMapping("/{key}")
    public ConfigurationDTO getByKey(@PathVariable String key) {
        return configurationService.findByKey(key);
    }

}