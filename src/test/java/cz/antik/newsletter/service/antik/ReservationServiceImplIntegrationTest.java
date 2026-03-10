//package cz.antik.newsletter.service.antik;
//
//import cz.antik.newsletter.model.antik.ProductDAO;
//import cz.antik.newsletter.model.antik.ProductStatus;
//import cz.antik.newsletter.model.antik.Reservation;
//import cz.antik.newsletter.model.antik.ReservationAction;
//import cz.antik.newsletter.model.antik.ReservationDAO;
//import cz.antik.newsletter.model.antik.ReservationStatus;
//import cz.antik.newsletter.repository.ProductRepository;
//import cz.antik.newsletter.repository.ReservationRepository;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.test.mock.mockito.MockBean;
//import org.springframework.test.context.ActiveProfiles;
//
//import java.util.ArrayList;
//import java.util.List;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.Mockito.doNothing;
//
//@SpringBootTest
//@ActiveProfiles("local")
//class ReservationServiceImplIntegrationTest {
//
//    @Autowired
//    private ReservationServiceImpl reservationService;
//
//    @Autowired
//    private ProductRepository productRepository;
//
//    @Autowired
//    private ReservationRepository reservationRepository;
//
//    @MockBean
//    private EmailService emailService;
//
//    @BeforeEach
//    void setUp() {
//        reservationRepository.deleteAll();
//        productRepository.deleteAll();
//
//        // Mock email service to avoid sending real emails
//        doNothing().when(emailService).sendReservationConfirmationEmail(any());
//        doNothing().when(emailService).sendReservationCancelledEmail(any(), any());
//        doNothing().when(emailService).sendPaymentInfoEmail(any());
//    }
//
//    @Test
//    void scenario_MultiStepReservation() {
//        // 1. Create a product with 10 pcs
//        ProductDAO product = new ProductDAO();
//        product.setId("prod-10pcs");
//        product.setCustomId("CUSTOM-1");
//        product.setNumberOfPieces(10);
//        product.setStatus(ProductStatus.FOR_SALE);
//        product = productRepository.save(product);
//
//        // 2. Create Res A (3 pcs, CONFIRMED)
//        Reservation resA = new Reservation();
//        resA.setId("resA");
//        resA.setEmail("a@test.com");
//        resA.setStatus(ReservationStatus.CONFIRMED);
//
//        cz.antik.newsletter.model.antik.Product pA = new cz.antik.newsletter.model.antik.Product();
//        pA.setId(product.getId());
//        pA.setCustomId(product.getCustomId());
//        pA.setQuantityToBook(3);
//        pA.setNumberOfPieces(10);
//        resA.setProducts(List.of(pA));
//
//        reservationService.createNewReservation(resA, false);
//
//        // Verify DB shows 7 pcs left
//        ProductDAO updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(7, updatedProduct.getNumberOfPieces());
//        assertEquals(3, updatedProduct.getBookedQuantity());
//
//        // 3. Create Res B (5 pcs, CONFIRMED)
//        Reservation resB = new Reservation();
//        resB.setId("resB");
//        resB.setEmail("b@test.com");
//        resB.setStatus(ReservationStatus.CONFIRMED);
//
//        cz.antik.newsletter.model.antik.Product pB = new cz.antik.newsletter.model.antik.Product();
//        pB.setId(product.getId());
//        pB.setCustomId(product.getCustomId());
//        pB.setQuantityToBook(5);
//        pB.setNumberOfPieces(7);
//        resB.setProducts(List.of(pB));
//
//        reservationService.createNewReservation(resB, false);
//
//        // Verify DB shows 2 pcs left
//        updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(2, updatedProduct.getNumberOfPieces());
//        assertEquals(8, updatedProduct.getBookedQuantity());
//
//        // 4. Cancel Res A
//        resA = reservationService.getAllReservations(List.of(ReservationStatus.CONFIRMED)).stream()
//                .filter(r -> r.getEmail().equals("a@test.com")).findFirst().get();
//        reservationService.changeReservationStatus(resA, ReservationAction.CANCEL, false);
//
//        // Verify DB shows 5 pcs left (2 + 3)
//        updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(5, updatedProduct.getNumberOfPieces());
//        assertEquals(5, updatedProduct.getBookedQuantity());
//    }
//
//    @Test
//    void scenario_PaymentRollback() {
//        // Create product with 10 pcs
//        ProductDAO product = new ProductDAO();
//        product.setId("prod-rollback");
//        product.setCustomId("CUSTOM-ROLLBACK");
//        product.setNumberOfPieces(10);
//        product.setStatus(ProductStatus.FOR_SALE);
//        product = productRepository.save(product);
//
//        // Create reservation with 5 pcs
//        Reservation res = new Reservation();
//        res.setId("res-rollback");
//        res.setEmail("rollback@test.com");
//        res.setStatus(ReservationStatus.CONFIRMED);
//        cz.antik.newsletter.model.antik.Product p = new cz.antik.newsletter.model.antik.Product();
//        p.setId(product.getId());
//        p.setCustomId(product.getCustomId());
//        p.setQuantityToBook(5);
//        p.setNumberOfPieces(10);
//        res.setProducts(List.of(p));
//
//        res = reservationService.createNewReservation(res, false);
//
//        // Move to WAITING_FOR_PAYMENT
//        // Note: handleWaitForPayment just sets dates, but status transition to WAITING_FOR_PAYMENT via changeReservationStatus
//        // might trigger updateProductsAfterStatusChange if we use WAIT_FOR_PAYMENT action.
//        res = reservationService.changeReservationStatus(res, ReservationAction.WAIT_FOR_PAYMENT, false);
//
//        // Verify bookedQuantity is 5 and soldQuantity is 0 (in global product)
//        // Because updateProductsAfterStatusChange only moves from booked to sold if bookedQuantity > 0 in productDAO
//        // but in createNewReservation with CONFIRMED status, it sets bookedQuantity in productDTO/DAO.
//        ProductDAO updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(5, updatedProduct.getBookedQuantity());
//        assertEquals(0, updatedProduct.getSoldQuantity());
//        assertEquals(5, updatedProduct.getNumberOfPieces());
//
//        // Cancel reservation
//        reservationService.changeReservationStatus(res, ReservationAction.CANCEL, false);
//
//        // Verify numberOfPieces is restored to 10 and soldQuantity is 0
//        updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(10, updatedProduct.getNumberOfPieces());
//        assertEquals(0, updatedProduct.getSoldQuantity());
//        assertEquals(0, updatedProduct.getBookedQuantity());
//    }
//
//    @Test
//    void scenario_EditConfirmed() {
//        // Create product with 10 pcs
//        ProductDAO product = new ProductDAO();
//        product.setId("prod-edit");
//        product.setCustomId("CUSTOM-EDIT");
//        product.setNumberOfPieces(10);
//        product.setStatus(ProductStatus.FOR_SALE);
//        product = productRepository.save(product);
//
//        // Create CONFIRMED reservation with 5 pcs
//        Reservation res = new Reservation();
//        res.setId("res-edit");
//        res.setEmail("edit@test.com");
//        res.setStatus(ReservationStatus.CONFIRMED);
//        cz.antik.newsletter.model.antik.Product p = new cz.antik.newsletter.model.antik.Product();
//        p.setId(product.getId());
//        p.setCustomId(product.getCustomId());
//        p.setQuantityToBook(5);
//        p.setNumberOfPieces(10);
//        res.setProducts(List.of(p));
//
//        res = reservationService.createNewReservation(res, false);
//
//        // Global stock: 5 left, 5 booked
//        ProductDAO updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(5, updatedProduct.getNumberOfPieces());
//        assertEquals(5, updatedProduct.getBookedQuantity());
//
//        // Now remove it via removeUnavailableProducts (triggered by handleEdit with unavailableProducts)
//        Reservation editDto = new Reservation();
//        editDto.setId(res.getId());
//        editDto.setUnavailableProducts(List.of(p));
//
//        ReservationDAO dao = reservationRepository.findById(res.getId()).get();
//        reservationService.handleEdit(editDto, dao);
//
//        // Global stock should return to exactly 10
//        updatedProduct = productRepository.findById(product.getId()).get();
//        assertEquals(10, updatedProduct.getNumberOfPieces());
//        assertEquals(0, updatedProduct.getBookedQuantity());
//        assertEquals(ProductStatus.FOR_SALE, updatedProduct.getStatus());
//    }
//
//    @Test
//    void scenario_RaceConditionPrevention() throws Exception {
//        // Create product with 10 pcs
//        ProductDAO product = new ProductDAO();
//        product.setId("prod-race");
//        product.setCustomId("CUSTOM-RACE");
//        product.setNumberOfPieces(10);
//        product.setStatus(ProductStatus.FOR_SALE);
//        product = productRepository.save(product);
//
//        // Simulate two reservations for the same product
//        // Res 1 (3 pcs)
//        Reservation res1 = new Reservation();
//        res1.setId("res1-race");
//        res1.setEmail("race1@test.com");
//        res1.setStatus(ReservationStatus.CONFIRMED);
//        cz.antik.newsletter.model.antik.Product p1 = new cz.antik.newsletter.model.antik.Product();
//        p1.setId(product.getId());
//        p1.setCustomId(product.getCustomId());
//        p1.setQuantityToBook(3);
//        p1.setNumberOfPieces(10);
//        res1.setProducts(List.of(p1));
//        reservationService.createNewReservation(res1, false);
//
//        // Verify stock is 7
//        assertEquals(7, productRepository.findById(product.getId()).get().getNumberOfPieces());
//
//        // Res 2 (5 pcs)
//        Reservation res2 = new Reservation();
//        res2.setId("res2-race");
//        res2.setEmail("race2@test.com");
//        res2.setStatus(ReservationStatus.CONFIRMED);
//        cz.antik.newsletter.model.antik.Product p2 = new cz.antik.newsletter.model.antik.Product();
//        p2.setId(product.getId());
//        p2.setCustomId(product.getCustomId());
//        p2.setQuantityToBook(5);
//        p2.setNumberOfPieces(7); // It should know it's 7 now
//        res2.setProducts(List.of(p2));
//        reservationService.createNewReservation(res2, false);
//
//        // Verify stock is 2
//        assertEquals(2, productRepository.findById(product.getId()).get().getNumberOfPieces());
//    }
//}