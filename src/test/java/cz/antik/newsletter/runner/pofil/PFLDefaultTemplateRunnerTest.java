package cz.antik.newsletter.runner.pofil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import cz.antik.newsletter.service.pofil.PFLOrderEventListener;

@ExtendWith(MockitoExtension.class)
class PFLDefaultTemplateRunnerTest {

    @Mock PFLEmailTemplateRepository repository;
    @InjectMocks PFLDefaultTemplateRunner runner;

    @Test
    void pickupTemplate_containsAddressAndHours() {
        when(repository.findByKey(anyString())).thenReturn(Optional.empty());
        runner.run(null);
        ArgumentCaptor<PFLEmailTemplateDAO> c = ArgumentCaptor.forClass(PFLEmailTemplateDAO.class);
        verify(repository, times(2)).save(c.capture());
        PFLEmailTemplateDAO t = c.getAllValues().stream()
            .filter(x -> PFLDefaultTemplateRunner.TMPL_READY_FOR_PICKUP.equals(x.getKey())).findFirst().orElseThrow();
        assertThat(t.getBody()).contains("Spomyšl čp. 147", "Po–Pá 9:00–17:00", "So 13:00–17:00", "##CISLOOBJEDNAVKY##");
        assertThat(t.getSubject()).contains("##CISLOOBJEDNAVKY##");
        assertThat(PFLDefaultTemplateRunner.TMPL_READY_FOR_PICKUP).isEqualTo(PFLOrderEventListener.TMPL_READY_FOR_PICKUP);
    }

    @Test
    void existingTemplates_areNeverOverwritten() {
        when(repository.findByKey(anyString())).thenReturn(Optional.of(new PFLEmailTemplateDAO()));
        runner.run(null);
        verify(repository, never()).save(any());
    }
}
