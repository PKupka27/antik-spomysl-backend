package cz.antik.newsletter.service.antik;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.*;
import cz.antik.newsletter.model.mappers.ReservationMapper;
import cz.antik.newsletter.repository.ReservationRepository;
import cz.antik.newsletter.service.GoogleDocsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReservationServiceImplCompatibleTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private ProductService productService;
    @Mock private EmailService emailService;
    @Mock private ReservationMapper reservationMapper;
    @Mock private GoogleDocsService googleDocsService;

    @InjectMocks
    private ReservationServiceImpl service;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void confirmReservation_shouldUpdateStatusAndSendConfirmationEmail() {
        // Given
        String reservationId = "res123";
        ReservationStatus oldStatus = ReservationStatus.NEW;

        Product product = new Product();
        product.setId("prod1");
        product.setStatus(ProductStatus.FOR_SALE);

        ReservationDAO dao = new ReservationDAO();
        dao.setId(reservationId);
        dao.setStatus(oldStatus);
        dao.setProducts(new ArrayList<>());

        Reservation reservationDto = new Reservation();
        reservationDto.setId(reservationId);
        reservationDto.setStatus(oldStatus);
        reservationDto.setNote("test note");
        reservationDto.setCustomerNote("customer note");
        reservationDto.setEndOfReservation(Instant.now());
        reservationDto.setProducts(List.of(product));
        reservationDto.setUnavailableProducts(new ArrayList<>());

        ReservationDAO savedDao = new ReservationDAO();
        savedDao.setId(reservationId);
        savedDao.setStatus(ReservationStatus.CONFIRMED);

        Reservation resultDto = new Reservation();
        resultDto.setId(reservationId);
        resultDto.setStatus(ReservationStatus.CONFIRMED);

        when(reservationRepository.findById(reservationId)).thenReturn(Optional.of(dao));
        when(reservationRepository.save(any())).thenReturn(savedDao);
        when(reservationMapper.toDTO(savedDao)).thenReturn(resultDto);

        // When
        Reservation result = service.changeReservationStatus(reservationDto, ReservationAction.CONFIRM, true);

        // Then
        assertNotNull(result);
        assertEquals(ReservationStatus.CONFIRMED, result.getStatus());
        verify(reservationRepository).save(any());
        verify(emailService).sendReservationConfirmationEmail(result);
    }

    @Test
    void confirmReservation_shouldFailIfNotInNewStatus() {
        // Given
        String id = "resX";
        ReservationDAO dao = new ReservationDAO();
        dao.setId(id);
        dao.setStatus(ReservationStatus.PAID); // not NEW

        when(reservationRepository.findById(id)).thenReturn(Optional.of(dao));

        Reservation input = new Reservation();
        input.setId(id);

        // When / Then
        ApiException ex = assertThrows(ApiException.class,
                                       () -> service.changeReservationStatus(input, ReservationAction.CONFIRM, false));

        assertEquals("Only NEW reservations can be confirmed", ex.getMessage());
    }
}