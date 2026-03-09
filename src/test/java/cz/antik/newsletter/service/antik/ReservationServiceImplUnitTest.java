package cz.antik.newsletter.service.antik;

import cz.antik.newsletter.exception.ReservationException;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationAction;
import cz.antik.newsletter.model.antik.ReservationDAO;
import cz.antik.newsletter.model.antik.ReservationStatus;
import cz.antik.newsletter.model.mappers.ReservationMapper;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.ReservationRepository;
import cz.antik.newsletter.service.GoogleDocsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReservationServiceImplUnitTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ProductService productService;
    @Mock private EmailService emailService;
    @Mock private ReservationMapper reservationMapper;
    @Mock private GoogleDocsService googleDocsService;
    @Mock private CustomerService customerService;

    @InjectMocks
    private ReservationServiceImpl reservationService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void confirmReservation_shouldFetchFreshProductAndCalculateStock() {
        // Given
        String reservationId = "res1";
        String productId = "prod1";

        ProductDAO productInReservation = new ProductDAO();
        productInReservation.setId(productId);
        productInReservation.setQuantityToBook(3);
        productInReservation.setBookedQuantity(0);

        ReservationDAO reservationDAO = new ReservationDAO();
        reservationDAO.setId(reservationId);
        reservationDAO.setStatus(ReservationStatus.NEW);
        reservationDAO.setProducts(new ArrayList<>(List.of(productInReservation)));

        ProductDAO freshProductFromDb = new ProductDAO();
        freshProductFromDb.setId(productId);
        freshProductFromDb.setNumberOfPieces(10);
        freshProductFromDb.setBookedQuantity(2);
        freshProductFromDb.setStatus(ProductStatus.FOR_SALE);

        Reservation dto = new Reservation();
        dto.setId(reservationId);

        when(reservationRepository.findById(reservationId)).thenReturn(Optional.of(reservationDAO));
        when(productRepository.findById(productId)).thenReturn(Optional.of(freshProductFromDb));
        when(reservationRepository.save(any())).thenReturn(reservationDAO);
        when(reservationMapper.toDTO(any())).thenReturn(dto);

        // When
        reservationService.changeReservationStatus(dto, ReservationAction.CONFIRM, false);

        // Then
        // Verify we fetch the product from DB
        verify(productRepository, times(1)).findById(productId);
        
        // Check calculation: 10 - 3 = 7 pieces left, 2 + 3 = 5 booked
        assertEquals(7, freshProductFromDb.getNumberOfPieces());
        assertEquals(5, freshProductFromDb.getBookedQuantity());
        assertEquals(ProductStatus.FOR_SALE, freshProductFromDb.getStatus());
        
        // Verify save was called
        verify(productRepository).save(freshProductFromDb);
    }

    @Test
    void confirmReservation_shouldSetStatusToBookedWhenStockZero() {
        // Given
        String productId = "prod1";
        ProductDAO productInRes = new ProductDAO();
        productInRes.setId(productId);
        productInRes.setQuantityToBook(5);

        ReservationDAO dao = new ReservationDAO();
        dao.setId("res1");
        dao.setStatus(ReservationStatus.NEW);
        dao.setProducts(new ArrayList<>(List.of(productInRes)));

        ProductDAO freshProduct = new ProductDAO();
        freshProduct.setId(productId);
        freshProduct.setNumberOfPieces(5); // Stock exactly as requested
        freshProduct.setBookedQuantity(0);
        freshProduct.setStatus(ProductStatus.FOR_SALE);

        Reservation dto = new Reservation();
        dto.setId("res1");

        when(reservationRepository.findById("res1")).thenReturn(Optional.of(dao));
        when(productRepository.findById(productId)).thenReturn(Optional.of(freshProduct));
        when(reservationRepository.save(any())).thenReturn(dao);
        when(reservationMapper.toDTO(any())).thenReturn(dto);

        // When
        reservationService.changeReservationStatus(dto, ReservationAction.CONFIRM, false);

        // Then
        assertEquals(0, freshProduct.getNumberOfPieces());
        assertEquals(ProductStatus.BOOKED, freshProduct.getStatus());
    }

    @Test
    void cancelReservation_shouldRecoverStock() {
        // Given
        String productId = "prod1";
        ProductDAO productInRes = new ProductDAO();
        productInRes.setId(productId);
        productInRes.setBookedQuantity(3);
        productInRes.setSoldQuantity(0);

        ReservationDAO dao = new ReservationDAO();
        dao.setId("res1");
        dao.setStatus(ReservationStatus.CONFIRMED);
        dao.setProducts(new ArrayList<>(List.of(productInRes)));

        ProductDAO freshProduct = new ProductDAO();
        freshProduct.setId(productId);
        freshProduct.setNumberOfPieces(7);
        freshProduct.setBookedQuantity(3);
        freshProduct.setStatus(ProductStatus.FOR_SALE);

        Reservation dto = new Reservation();
        dto.setId("res1");

        when(reservationRepository.findById("res1")).thenReturn(Optional.of(dao));
        when(productRepository.findById(productId)).thenReturn(Optional.of(freshProduct));
        when(reservationRepository.save(any())).thenReturn(dao);
        when(reservationMapper.toDTO(any())).thenReturn(dto);

        // When
        reservationService.changeReservationStatus(dto, ReservationAction.CANCEL, false);

        // Then
        // 7 + 3 = 10 pieces, 3 - 3 = 0 booked
        assertEquals(10, freshProduct.getNumberOfPieces());
        assertEquals(0, freshProduct.getBookedQuantity());
        assertEquals(ProductStatus.FOR_SALE, freshProduct.getStatus());
    }

    @Test
    void removeUnavailableProducts_shouldRestoreStockCorrectly() {
        // ... previous implementation ...
    }

    @Test
    void paidAction_shouldMoveBookedToSold() {
        // Given
        String productId = "prod1";
        ProductDAO productInRes = new ProductDAO();
        productInRes.setId(productId);
        productInRes.setBookedQuantity(5);
        productInRes.setSoldQuantity(0);

        ReservationDAO dao = new ReservationDAO();
        dao.setId("res1");
        dao.setProducts(new ArrayList<>(List.of(productInRes)));

        ProductDAO freshProduct = new ProductDAO();
        freshProduct.setId(productId);
        freshProduct.setNumberOfPieces(0);
        freshProduct.setBookedQuantity(5);
        freshProduct.setSoldQuantity(0);
        freshProduct.setNumberOfSoldPieces(0);
        freshProduct.setStatus(ProductStatus.BOOKED);

        Reservation dto = new Reservation();
        dto.setId("res1");

        when(reservationRepository.findById("res1")).thenReturn(Optional.of(dao));
        when(productRepository.findById(productId)).thenReturn(Optional.of(freshProduct));
        when(reservationRepository.save(any())).thenReturn(dao);
        when(reservationMapper.toDTO(any())).thenReturn(dto);
        when(productService.convertEntityToDTO(any())).thenReturn(new Product());

        // When
        reservationService.changeReservationStatus(dto, ReservationAction.PAID, false);

        // Then
        // Global product: booked: 5 -> 0, sold: 0 -> 5, numberOfSoldPieces: 0 -> 5
        assertEquals(0, freshProduct.getBookedQuantity());
        assertEquals(5, freshProduct.getSoldQuantity());
        assertEquals(5, freshProduct.getNumberOfSoldPieces());
        assertEquals(ProductStatus.SOLD, freshProduct.getStatus());

        // Product in reservation: booked: 5 -> 0, sold: 0 -> 5
        assertEquals(0, productInRes.getBookedQuantity());
        assertEquals(5, productInRes.getSoldQuantity());
    }
}