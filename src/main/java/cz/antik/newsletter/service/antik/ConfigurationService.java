package cz.antik.newsletter.service.antik;

import cz.antik.newsletter.model.antik.ConfigurationDTO;

public interface ConfigurationService {

    ConfigurationDTO findByKey(String key);

    ConfigurationDTO saveConfiguration(ConfigurationDTO configurationDTO);
}