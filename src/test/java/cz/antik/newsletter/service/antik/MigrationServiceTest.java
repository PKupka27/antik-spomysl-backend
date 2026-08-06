package cz.antik.newsletter.service.antik;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class MigrationServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private MigrationService migrationService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testMigrateQuantities_FixForSale() {
        ProductDAO p = new ProductDAO();
        p.setId("p1");
        p.setStatus(ProductStatus.FOR_SALE);
        p.setNumberOfPieces(0);
        p.setBookedQuantity(5); // Stale data

        when(productRepository.findAll()).thenReturn(Collections.singletonList(p));

        migrationService.migrateQuantities();

        assertEquals(1, p.getNumberOfPieces());
        assertEquals(0, p.getBookedQuantity());
        assertEquals(0, p.getSoldQuantity());
        assertEquals(0, p.getQuantityToBook());
        verify(productRepository, times(2)).saveAll(any());
    }

    @Test
    void testMigrateQuantities_BookedProduct() {
        ProductDAO p = new ProductDAO();
        p.setId("p1");
        p.setStatus(ProductStatus.BOOKED);
        p.setNumberOfPieces(0);
        p.setBookedQuantity(0); // Needs initialization

        when(productRepository.findAll()).thenReturn(Collections.singletonList(p));

        migrationService.migrateQuantities();

        assertEquals(0, p.getNumberOfPieces());
        assertEquals(1, p.getBookedQuantity());
        verify(productRepository, times(2)).saveAll(any());
    }

    @Test
    void testMigrateQuantities_MultiPieceForSale() {
        ProductDAO p = new ProductDAO();
        p.setId("p1");
        p.setStatus(ProductStatus.FOR_SALE);
        p.setNumberOfPieces(10);
        p.setBookedQuantity(2); // Should be cleared as it's FOR_SALE now

        when(productRepository.findAll()).thenReturn(Collections.singletonList(p));

        migrationService.migrateQuantities();

        assertEquals(10, p.getNumberOfPieces());
        assertEquals(0, p.getBookedQuantity());
    }
}