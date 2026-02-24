package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.exception.ReservationException;
import cz.antik.newsletter.model.ProductPieceAction;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.CustomerDTO;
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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    private static final Logger logger = LoggerFactory.getLogger(ReservationServiceImpl.class);

    private final ReservationRepository reservationRepository;
    private final ProductService productService;
    private final EmailService emailService;
    private final ReservationMapper reservationMapper;
    private final GoogleDocsService googleDocsService;
    private final CustomerService customerService;

    private final EnumMap<ReservationAction, BiConsumer<Reservation, ReservationDAO>> handlers = new EnumMap<>(Map.of(
        ReservationAction.EDIT, this::handleEdit,
        ReservationAction.CONFIRM, this::handleConfirm,
        ReservationAction.CANCEL, this::handleCancel,
        ReservationAction.COMPLETE, this::handleComplete,
        ReservationAction.LEND, this::handleLend,
        ReservationAction.RETURN, this::handleReturn,
        ReservationAction.RETURN_FROM_LENDING, this::handleReturnFromLending,
        ReservationAction.PAID, this::handlePaid,
        ReservationAction.WAIT_FOR_PAYMENT, this::handleWaitForPayment,
        ReservationAction.DIVIDE, this::handleDivide
    ));
    private final ProductRepository productRepository;

    @Override
    public List<Reservation> getAllReservations(List<ReservationStatus> statuses) {
        return reservationRepository.findBystatusesIn(statuses).stream()
            .map(reservationMapper::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public Reservation saveReservation(Reservation reservation) {
        // 1. Fetch existing entity from DB
        ReservationDAO existingDAO = reservationRepository.findById(reservation.getId())
            .orElse(new ReservationDAO());

        // 2. Map changes onto the existing managed object
        reservationMapper.updateDAOFromDTO(reservation, existingDAO);

        // 3. Save the managed object
        return reservationMapper.toDTO(reservationRepository.save(existingDAO));
    }

    @Override
    public Reservation changeReservationStatus(Reservation reservation, ReservationAction action, boolean sendEmail) {
        logger.info("Changing reservation status for reservation with id {}", reservation.getId());

        ReservationDAO dao = reservationRepository.findById(reservation.getId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));

        ReservationStatus previousStatus = dao.getStatus();

        if (action == ReservationAction.CONFIRM && dao.getStatus() != ReservationStatus.NEW) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Only NEW reservations can be confirmed");
        }

        handlers.get(action).accept(reservation, dao);

        if(action == ReservationAction.CONFIRM) {
            dao = reservationRepository.findById(reservation.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));
        }
        if (action != ReservationAction.EDIT && action != ReservationAction.DIVIDE) {
            dao.setStatus(getReservationStatusByReservationStatus(action));
        }
        ReservationDAO saved = reservationRepository.save(dao);
        Reservation result = reservationMapper.toDTO(saved);

        handlePostActions(result, action, previousStatus, reservation, sendEmail);

        logger.info("Changing reservation status for reservation with id {} completed", reservation.getId());
        return result;
    }

    private void handlePostActions(Reservation result, ReservationAction action, ReservationStatus previousStatus, Reservation originalRequest,
                                   boolean sendEmail) {
        if (!sendEmail) {
            return;
        }

        switch (action) {
            case CANCEL -> {
                if (previousStatus == ReservationStatus.NEW) {
                    emailService.sendProductsNotAvailableEmail(result);
                } else {
                    emailService.sendReservationCancelledEmail(result.getEmail(), result.getProducts());
                }
            }
            case WAIT_FOR_PAYMENT -> emailService.sendPaymentInfoEmail(result);
            case CONFIRM, LEND, RETURN, EDIT, DIVIDE -> {
                result.setUnavailableProducts(originalRequest.getUnavailableProducts());
                if (result.getStatus() != ReservationStatus.PAID && action != ReservationAction.DIVIDE) {
                    emailService.sendReservationConfirmationEmail(result);
                }
            }
            default -> {
            }
        }
    }

    private void handleEdit(Reservation dto, ReservationDAO dao) {
        dao.setEndOfReservation(dto.getEndOfReservation());
        dao.setNote(dto.getNote());
        dao.setCustomerNote(dto.getCustomerNote());
        removeUnavailableProducts(dto, dao);
    }

    private void handleConfirm(Reservation dto, ReservationDAO dao) {
        dao.setDateConfirmed(Instant.now());
        updateCommonFields(dto, dao);
        updateProductsAfterStatusChange(dto, ReservationAction.CONFIRM);
    }

    private void handleCancel(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dto, ReservationAction.CANCEL);
    }

    private void handleComplete(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dto, ReservationAction.COMPLETE);
    }

    private void handleLend(Reservation dto, ReservationDAO dao) {
        dao.setDateOfLending(Instant.now());
        updateProductsAfterStatusChange(dto, ReservationAction.LEND);
        updateCommonFields(dto, dao);
    }

    private void handleReturn(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dto, ReservationAction.RETURN);
    }

    private void handleReturnFromLending(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dto, ReservationAction.RETURN_FROM_LENDING);
    }

    private void handlePaid(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dto, ReservationAction.PAID);
    }

    private void handleWaitForPayment(Reservation dto, ReservationDAO dao) {
        dao.setEndOfReservation(LocalDate.now().plusDays(4).atStartOfDay(ZoneId.systemDefault()).toInstant());
        dao.setTransportPrice(dto.getTransportPrice());
    }

    private void handleDivide(Reservation dto, ReservationDAO dao) {
        ReservationDAO duplicated = reservationMapper.duplicate(dao);
        duplicated.setProducts(dto.getUnavailableProducts().stream()
                                   .map(productService::convertDTOtoEntity)
                                   .collect(Collectors.toList()));
        reservationRepository.save(duplicated);
        removeProducts(dto, dao);
    }

    private void updateCommonFields(Reservation dto, ReservationDAO dao) {
        dao.setNote(dto.getNote());
        dao.setCustomerNote(dto.getCustomerNote());
        if (dto.getEndOfReservation() != null) {
            dao.setEndOfReservation(dto.getEndOfReservation().plus(10, ChronoUnit.HOURS));
        }
        removeUnavailableProducts(dto, dao);
    }

    private void removeUnavailableProducts(Reservation dto, ReservationDAO dao) {
        if (dto.getUnavailableProducts() == null || dto.getUnavailableProducts().isEmpty()) {
            return;
        }

        dao.getProducts().removeAll(dto.getUnavailableProducts().stream()
                                        .map(productService::convertDTOtoEntity)
                                        .collect(Collectors.toList()));

        if (dao.getStatus() != ReservationStatus.PAID) {
            productService.saveProducts(dto.getUnavailableProducts().stream()
                                            .peek(p -> p.setStatus(ProductStatus.FOR_SALE))
                                            .collect(Collectors.toList()));
        }
    }

    private void removeProducts(Reservation dto, ReservationDAO dao) {
        dao.getProducts().removeAll(dto.getUnavailableProducts().stream()
                                        .map(productService::convertDTOtoEntity)
                                        .collect(Collectors.toList()));
    }

    private void updateProductsAfterStatusChange(Reservation dto, ReservationAction action) {
        List<Product> changed = dto.getProducts().stream()
            .filter(Objects::nonNull)
            .map(product -> {
                if (!product.getStatus().equals(ReservationStatus.SOLD)) {

                    if (action == ReservationAction.COMPLETE) {
                        // When confirming, reduce numberOfPieces by quantityToBook

                        product.setNumberOfSoldPieces(product.getQuantityToBook());
                        product.setQuantityToBook(0);// prevent negative
                    }

                    if (action == ReservationAction.WAIT_FOR_PAYMENT) {
                        // When confirming, reduce numberOfPieces by quantityToBook
                        product.setNumberOfSoldPieces(product.getQuantityToBook());
                        product.setQuantityToBook(0);// prevent negative
                        if (product.getNumberOfPieces() == 0) {
                            product.setStatus(getProductStatusByReservationStatus(action));
                            return product;
                        } else {
                            product.setStatus(ProductStatus.FOR_SALE);
                            return product;
                        }
                    }

                    if (action == ReservationAction.CANCEL) {
                        if (dto.getStatus() != ReservationStatus.NEW) {
                            var newNumberOfPieces = product.getNumberOfPieces() + product.getQuantityToBook();
                            product.setNumberOfPieces(newNumberOfPieces);
                        }
                        product.setQuantityToBook(0);
                    }

                    if (action == ReservationAction.CONFIRM) {
                        var newNumberOfPieces = product.getNumberOfPieces() - product.getQuantityToBook();
                        product.setNumberOfPieces(newNumberOfPieces);
                    }

                    if ((action == ReservationAction.CANCEL || action == ReservationAction.RETURN_FROM_LENDING) && product.getDiscountedPrice() != null) {
                        product.setStatus(ProductStatus.DISCOUNTED);
                    } else {
                        if (product.getNumberOfPieces() == 0) {
                            product.setStatus(getProductStatusByReservationStatus(action));
                            return product;
                        } else {
                            product.setStatus(ProductStatus.FOR_SALE);
                            return product;
                        }
                    }
                }
                return product;
            })
            .collect(Collectors.toList());


        dto.setProducts(productService.saveProducts(changed));
        saveReservation(dto);
    }

    @Override
    public void checkExpirationComingReservations() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        Instant start = tomorrow.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant end = tomorrow.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

        List<ReservationDAO> expiringReservations = reservationRepository.findReservationsExpiringTomorow(start, end);
        logger.info("Found expiring reservations: {}", expiringReservations.size());

        expiringReservations.forEach(reservationDAO ->
                                         emailService.sendReservationExpirationReminderEmail(
                                             reservationDAO.getEmail(),
                                             reservationDAO.getProducts().stream()
                                                 .map(productService::convertEntityToDTO)
                                                 .collect(Collectors.toList())
                                         ));
    }

    @Override
    public Reservation createNewReservation(Reservation reservation, boolean sendEmail) {
        var unavailableProducts = getUnavailableProductCustomIds(reservation);
        if (!unavailableProducts.isEmpty()) {
            throw new ReservationException(HttpStatus.CONFLICT, "Nedostupné produkty: " + String.join(",", unavailableProducts));
        }
        customerService.createCustomer(new CustomerDTO(null, reservation.getName(),
                                                       reservation.getSurname(), reservation.getEmail().toLowerCase(), reservation.getPhone()));
        if (reservation.getStatus() == ReservationStatus.CONFIRMED || reservation.getStatus() == ReservationStatus.LENT) {
            List<Product> updatedProducts = productService.saveProducts(
                reservation.getProducts().stream()
                    .peek(product -> {
                        if ((product.getQuantityToBook() < product.getNumberOfPieces())) {
                            product.setNumberOfPieces(product.getNumberOfPieces() - product.getQuantityToBook());
                        } else {
                            product.setStatus(
                                reservation.getStatus() == ReservationStatus.CONFIRMED ? ProductStatus.BOOKED : ProductStatus.LENT);
                        }

                    })
                    .collect(Collectors.toList()));
            reservation.setProducts(updatedProducts);
            Reservation saved = reservationMapper.toDTO(reservationRepository.save(reservationMapper.toDAO(reservation)));
            if (sendEmail) {
                emailService.sendReservationConfirmationEmail(saved);
            }
            return saved;
        }

        Reservation finalReservation;
        Optional<ReservationDAO> existing = reservationRepository.findByEmailIgnoreCaseAndStatus(reservation.getEmail(), ReservationStatus.NEW);
        if (existing.isPresent()) {
            ReservationDAO dao = existing.get();
            dao.setMessage(dao.getMessage() + "\n" + reservation.getMessage());

            List<String> productIds = dao.getProducts().stream().map(ProductDAO::getId).collect(Collectors.toList());
            List<Product> newProducts = reservation.getProducts().stream()
                .filter(product -> !productIds.contains(product.getId()))
                .collect(Collectors.toList());
            if (!newProducts.isEmpty()) {
                dao.getProducts().addAll(newProducts.stream().map(productService::convertDTOtoEntity).collect(Collectors.toList()));
            }
            finalReservation = reservationMapper.toDTO(dao);
        } else {
            productService.saveProducts(reservation.getProducts());
            finalReservation = reservation;
        }
        checkStoreApprovals(finalReservation);
        ReservationDAO finalDao = reservationRepository.save(reservationMapper.toDAO(finalReservation));
        return reservationMapper.toDTO(finalDao);
    }

    private void checkStoreApprovals(Reservation reservation) {
        if (hasDifferentPlacements(reservation.getProducts())) {
            Set<ProductPlacement> placements = reservation.getProducts().stream()
                .map(Product::getPlacement)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

            // Set approved flags based on what is missing
            reservation.setApprovedByOldStore(!placements.contains(ProductPlacement.OLD_STORE));
            reservation.setApprovedByNewStore(!placements.contains(ProductPlacement.NEW_STORE));
            reservation.setApprovedByRental(!placements.contains(ProductPlacement.RENTAL));
        } else {
            reservation.setApprovedByOldStore(true);
            reservation.setApprovedByNewStore(true);
            reservation.setApprovedByRental(true);
        }
    }

    private boolean hasDifferentPlacements(List<Product> products) {
        if (products == null || products.size() < 2) {
            return false;
        }
        long distinctPlacements = products.stream()
            .map(Product::getPlacement)
            .filter(Objects::nonNull)
            .distinct()
            .count();
        return distinctPlacements > 1;
    }


    private List<String> getUnavailableProductCustomIds(Reservation reservation) {
        return reservation.getProducts().stream()
            .map(product -> productRepository.findByCustomId(product.getCustomId()))
            .filter(product -> product.getStatus() == ProductStatus.BOOKED
                               || product.getStatus() == ProductStatus.SOLD
                               || product.getStatus() == ProductStatus.WITHDRAWN
                               || product.getStatus() == ProductStatus.LENT)
            .map(ProductDAO::getCustomId)
            .collect(Collectors.toList());
    }

    @Override
    public Reservation addProducts(String id, List<Product> products) {
        ReservationDAO dao = reservationRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));

        dao.getProducts().addAll(products.stream().map(productService::convertDTOtoEntity).collect(Collectors.toList()));

        if (dao.getStatus() == ReservationStatus.CONFIRMED) {
            productService.saveProducts(products.stream()
                                            .peek(product -> product.setStatus(ProductStatus.BOOKED))
                                            .collect(Collectors.toList()));
        } else if (dao.getStatus() == ReservationStatus.PAID) {
            productService.saveProducts(products.stream()
                                            .peek(product -> product.setStatus(ProductStatus.SOLD))
                                            .collect(Collectors.toList()));
        }

        return reservationMapper.toDTO(reservationRepository.save(dao));
    }

    @Override
    public Reservation generateDocument(String id) {
        ReservationDAO dao = reservationRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, String.format("Reservation with id %s not found", id)));

        try {
            String docUrl = googleDocsService.createProductCatalog(
                reservationMapper.toDTO(dao).getProducts(),
                String.format("Rezervace pro  %s  %s", dao.getName(), dao.getDateCreated())
            );
            dao.setGeneratedDocUrl(docUrl);
            return reservationMapper.toDTO(reservationRepository.save(dao));
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Error while creating product catalog: " + e.getMessage());
        }
    }

    @Override
    public void deleteOldReservations() {
        Instant threeMonthsAgo = Instant.now().minus(90, ChronoUnit.DAYS);
        List<ReservationDAO> outdatedReservations = reservationRepository.findByLastUpdatedBefore(threeMonthsAgo);

        logger.info("Found {} outdated reservations to delete", outdatedReservations.size());
        reservationRepository.deleteAll(outdatedReservations);
    }

    @Override
    public Reservation approveReservationSection(String id, String productPlacement, Reservation reservation) {
        ReservationDAO dao = reservationRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));

        updateCommonFields(reservation, dao);
        dao.setNote(reservation.getNote());
        dao.setCustomerNote(reservation.getCustomerNote());
        dao.setEndOfReservation(reservation.getEndOfReservation());
        removeUnavailableProducts(reservation, dao);

        var prodPlacement = ProductPlacement.valueOf(productPlacement);
        switch (prodPlacement) {
            case ProductPlacement.OLD_STORE:
                dao.setApprovedByOldStore(true);
                break;
            case ProductPlacement.NEW_STORE:
                dao.setApprovedByNewStore(true);
                break;
            case ProductPlacement.RENTAL:
                dao.setApprovedByRental(true);
                break;
        }

        if (dao.isApprovedByRental() && dao.isApprovedByOldStore() && dao.isApprovedByNewStore()) {
            return this.changeReservationStatus(reservation, ReservationAction.CONFIRM, true);
        } else {
            return reservationMapper.toDTO(reservationRepository.save(dao));
        }
    }

    @Override
    public Reservation editProdictPieceAmount(String id, String productId, ProductPieceAction action) {
        ProductDAO product = productRepository.findById(productId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));

        var reservation = reservationRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));

        switch (action) {
            case PLUS -> {
                reservation.getProducts().stream().forEach(productDAO -> {
                    if (productDAO.getId().equals(productId)) {
                        if (reservation.getStatus() != ReservationStatus.NEW) {
                            productDAO.setNumberOfPieces(productDAO.getNumberOfPieces() - 1);
                        }
                        productDAO.setQuantityToBook(productDAO.getQuantityToBook() + 1);
                        if (reservation.getStatus() != ReservationStatus.NEW) {
                            product.setNumberOfPieces(product.getNumberOfPieces() - 1);
                        }
                        product.setQuantityToBook(product.getQuantityToBook() + 1);

                    }
                });
            }
            case MINUS -> {
                reservation.getProducts().stream().forEach(productDAO -> {
                    if (productDAO.getId().equals(productId)) {
                        if (reservation.getStatus() != ReservationStatus.NEW) {
                            productDAO.setNumberOfPieces(productDAO.getNumberOfPieces() + 1);
                        }
                        productDAO.setQuantityToBook(productDAO.getQuantityToBook() - 1);
                        if (reservation.getStatus() != ReservationStatus.NEW) {
                            product.setNumberOfPieces(product.getNumberOfPieces() + 1);
                        }
                        product.setQuantityToBook(product.getQuantityToBook() - 1);

                    }
                });
            }
        }
        productRepository.save(product);
        return reservationMapper.toDTO(reservationRepository.save(reservation));
    }


    private ProductStatus getProductStatusByReservationStatus(ReservationAction action) {
        return switch (action) {
            case CONFIRM, RETURN -> ProductStatus.BOOKED;
            case CANCEL, RETURN_FROM_LENDING -> ProductStatus.FOR_SALE;
            case COMPLETE, PAID -> ProductStatus.SOLD;
            case LEND -> ProductStatus.LENT;
            default -> throw new ApiException(HttpStatus.NOT_FOUND, "Invalid action for product status mapping");
        };
    }

    private ReservationStatus getReservationStatusByReservationStatus(ReservationAction action) {
        return switch (action) {
            case CONFIRM, RETURN -> ReservationStatus.CONFIRMED;
            case CANCEL -> ReservationStatus.CANCELLED;
            case COMPLETE -> ReservationStatus.SOLD;
            case WAIT_FOR_PAYMENT -> ReservationStatus.WAITING_FOR_PAYMENT;
            case LEND -> ReservationStatus.LENT;
            case PAID -> ReservationStatus.PAID;
            case RETURN_FROM_LENDING, ARCHIVE -> ReservationStatus.RESOLVED;
            default -> throw new ApiException(HttpStatus.NOT_FOUND, "Invalid action for reservation status mapping");
        };
    }
}