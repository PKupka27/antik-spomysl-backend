package cz.antik.newsletter.service;

import org.junit.jupiter.api.Test;

import cz.antik.newsletter.service.antik.EmailService;
import cz.antik.newsletter.service.antik.ProductService;
import cz.antik.newsletter.service.antik.ReservationService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduledJobTranslationTest {

    private final TranslationService translationService = mock(TranslationService.class);
    private final ScheduledJob job = new ScheduledJob(mock(EmailService.class), mock(ProductService.class),
        mock(ReservationService.class), translationService);

    @Test
    void productTranslationFailure_stillRunsSeoTranslation() {
        when(translationService.translatePendingProducts()).thenThrow(new RuntimeException("gemini down"));
        when(translationService.translatePendingSeo()).thenReturn(TranslationService.SeoTranslationRun.empty());

        job.scheduleTranslations();

        verify(translationService).translatePendingSeo();
    }

    @Test
    void seoTranslationFailure_doesNotPropagate() {
        when(translationService.translatePendingProducts()).thenReturn(0);
        when(translationService.translatePendingSeo()).thenThrow(new RuntimeException("boom"));

        job.scheduleTranslations();

        verify(translationService).translatePendingProducts();
    }
}
