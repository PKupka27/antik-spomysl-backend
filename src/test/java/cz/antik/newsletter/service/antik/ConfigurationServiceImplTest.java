package cz.antik.newsletter.service.antik;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mapstruct.factory.Mappers;

import cz.antik.newsletter.model.antik.ConfigurationDAO;
import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.model.mappers.ConfigurationMapper;
import cz.antik.newsletter.repository.ConfigurationRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConfigurationServiceImplTest {

    @Mock ConfigurationRepository repository;
    @Spy ConfigurationMapper mapper = Mappers.getMapper(ConfigurationMapper.class);

    @InjectMocks ConfigurationServiceImpl service;

    @Test
    void newKey_withEmptyId_savesWithNullId() {
        when(repository.findByKey("EUR_CZK")).thenReturn(null);
        when(repository.save(any(ConfigurationDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        service.saveConfiguration(new ConfigurationDTO("", "EUR_CZK", "24.35"));

        ArgumentCaptor<ConfigurationDAO> captor = ArgumentCaptor.forClass(ConfigurationDAO.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getId()).isNull();
        assertThat(captor.getValue().getKey()).isEqualTo("EUR_CZK");
        assertThat(captor.getValue().getValue()).isEqualTo("24.35");
    }

    @Test
    void existingKey_updatesValue_keepsId() {
        ConfigurationDAO existing = new ConfigurationDAO("abc123", "EUR_CZK", "27.0");
        when(repository.findByKey("EUR_CZK")).thenReturn(existing);
        when(repository.save(any(ConfigurationDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        ConfigurationDTO result = service.saveConfiguration(new ConfigurationDTO("", "EUR_CZK", "24.35"));

        ArgumentCaptor<ConfigurationDAO> captor = ArgumentCaptor.forClass(ConfigurationDAO.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("abc123");
        assertThat(captor.getValue().getValue()).isEqualTo("24.35");
        assertThat(result.getId()).isEqualTo("abc123");
    }

    @Test
    void blankKey_throws() {
        assertThatThrownBy(() -> service.saveConfiguration(new ConfigurationDTO(null, "  ", "x")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Configuration key is required");
        verify(repository, never()).save(any());
    }
}
