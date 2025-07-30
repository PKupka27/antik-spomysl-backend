package cz.antik.newsletter.service.antik;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.model.antik.ConfigurationDAO;
import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.model.mappers.ConfigurationMapper;
import cz.antik.newsletter.repository.ConfigurationRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ConfigurationServiceImpl implements ConfigurationService {

    private final ConfigurationRepository configurationRepository;

    private final ConfigurationMapper configurationMapper;

    @Override
    public ConfigurationDTO findByKey(String key) {
        return configurationMapper.toDTO(configurationRepository.findByKey(key));
    }

    @Override
    public ConfigurationDTO saveConfiguration(ConfigurationDTO configurationDTO) {
        ConfigurationDAO configurationDAO = configurationRepository.findByKey(configurationDTO.getKey());
        if(configurationDAO != null) {
            configurationDAO.setValue(configurationDTO.getValue());
            return configurationMapper.toDTO(configurationRepository.save(configurationDAO));
        } else {
            return configurationMapper.toDTO(configurationRepository.save(configurationMapper.toDAO(configurationDTO)));
        }
    }
}