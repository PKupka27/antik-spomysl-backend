package cz.antik.newsletter.service.antik;

import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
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
import cz.antik.newsletter.repository.SoldProductRepository;
import cz.antik.newsletter.service.GoogleDocsService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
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
    private final SoldProductRepository soldProductRepository;

    @Override
    public List<Reservation> getAllReservations(List<ReservationStatus> statuses) {
        return reservationRepository.findBystatusesIn(statuses).stream()
            .map(reservationMapper::toDTO)
            .toList();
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

    public void handleEdit(Reservation dto, ReservationDAO dao) {
        dao.setEndOfReservation(toStartOfDayPrague(dto.getEndOfReservation()));
        dao.setNote(dto.getNote());
        dao.setCustomerNote(dto.getCustomerNote());
        removeUnavailableProducts(dto, dao);
        reservationRepository.save(dao);
    }

    private void handleConfirm(Reservation dto, ReservationDAO dao) {
        dao.setDateConfirmed(Instant.now());
        updateCommonFields(dto, dao);
        updateProductsAfterStatusChange(dao, ReservationAction.CONFIRM);
    }

    private void handleCancel(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dao, ReservationAction.CANCEL);
    }

    private void handleComplete(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dao, ReservationAction.COMPLETE);
    }

    private void handleLend(Reservation dto, ReservationDAO dao) {
        dao.setDateOfLending(Instant.now());
        updateCommonFields(dto, dao);
        updateProductsAfterStatusChange(dao, ReservationAction.LEND);
    }

    private void handleReturn(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dao, ReservationAction.RETURN);
    }

    private void handleReturnFromLending(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dao, ReservationAction.RETURN_FROM_LENDING);
    }

    private void handlePaid(Reservation dto, ReservationDAO dao) {
        updateProductsAfterStatusChange(dao, ReservationAction.PAID);
    }

    private void handleWaitForPayment(Reservation dto, ReservationDAO dao) {
        dao.setEndOfReservation(LocalDate.now(ZoneId.of("Europe/Prague")).plusDays(4).atStartOfDay(ZoneId.of("Europe/Prague")).toInstant());
        dao.setTransportPrice(dto.getTransportPrice());
    }

    private void handleDivide(Reservation dto, ReservationDAO dao) {
        ReservationDAO duplicated = reservationMapper.duplicate(dao);
        List<ProductDAO> productsToMove = dao.getProducts().stream()
            .filter(p -> dto.getUnavailableProducts().stream().anyMatch(up -> up.getId().equals(p.getId())))
            .toList();

        duplicated.setProducts(new ArrayList<>(productsToMove));
        reservationRepository.save(duplicated);

        dao.getProducts().removeAll(productsToMove);
        reservationRepository.save(dao);
    }

    private void updateCommonFields(Reservation dto, ReservationDAO dao) {
        dao.setNote(dto.getNote());
        dao.setCustomerNote(dto.getCustomerNote());
        if (dto.getEndOfReservation() != null) {
            dao.setEndOfReservation(toStartOfDayPrague(dto.getEndOfReservation()));
        }
        removeUnavailableProducts(dto, dao);
    }

    private void removeUnavailableProducts(Reservation dto, ReservationDAO dao) {
        if (dto.getUnavailableProducts() == null || dto.getUnavailableProducts().isEmpty()) {
            return;
        }

        List<ProductDAO> productsToSave = new ArrayList<>();

        for (Product unavailableProduct : dto.getUnavailableProducts()) {
            ProductDAO globalProduct = productRepository.findById(unavailableProduct.getId()).orElse(null);
            if (globalProduct == null) {
                continue;
            }

            dao.getProducts().stream()
                .filter(p -> p.getId().equals(globalProduct.getId()))
                .findFirst()
                .ifPresent(p -> {
                    // Only return pieces that were actually moved out of numberOfPieces:
                    // - bookedQuantity: subtracted during CONFIRM
                    // - soldQuantity:   subtracted during PAID/COMPLETE
                    // quantityToBook is NOT added back — those pieces were never deducted
                    // (deduction happens in updateProductsAfterStatusChange which runs after this method)
                    globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() + p.getBookedQuantity() + p.getSoldQuantity());
                    globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() - p.getSoldQuantity());
                    globalProduct.setBookedQuantity(Math.max(0, globalProduct.getBookedQuantity() - p.getBookedQuantity()));
                    globalProduct.setSoldQuantity(0);
                    globalProduct.setQuantityToBook(0);

                    if (globalProduct.getNumberOfPieces() > 0) {
                        globalProduct.setStatus(globalProduct.getDiscountedPrice() != null ? ProductStatus.DISCOUNTED : ProductStatus.FOR_SALE);
                    } else {
                        globalProduct.setStatus(ProductStatus.BOOKED);
                    }
                    productsToSave.add(globalProduct);
                });
        }

        productRepository.saveAll(productsToSave);
        dao.getProducts().removeIf(p -> dto.getUnavailableProducts().stream().anyMatch(up -> up.getId().equals(p.getId())));
    }

    private void removeProducts(Reservation dto, ReservationDAO dao) {
        dao.getProducts().removeAll(dto.getUnavailableProducts().stream()
                                        .map(productService::convertDTOtoEntity)
                                        .toList());
    }

    private void updateProductsAfterStatusChange(ReservationDAO dao, ReservationAction action) {
        for (ProductDAO productDAO : dao.getProducts()) {
            ProductDAO globalProduct = productRepository.findById(productDAO.getId())
                .orElseThrow(() -> new ReservationException(HttpStatus.NOT_FOUND, "Product not found: " + productDAO.getCustomId()));

            // Skip only if the product was sold in a DIFFERENT reservation (this reservation has no claim on it)
            boolean reservationHasNoClaim = productDAO.getSoldQuantity() == 0 && productDAO.getBookedQuantity() == 0;
            if (globalProduct.getStatus().equals(ProductStatus.SOLD) && reservationHasNoClaim && action != ReservationAction.CANCEL) {
                continue;
            }

            if (action == ReservationAction.COMPLETE || action == ReservationAction.PAID) {
                int bookedDelta = productDAO.getBookedQuantity();
                globalProduct.setSoldQuantity(globalProduct.getSoldQuantity() + bookedDelta);
                globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() + bookedDelta);
                globalProduct.setBookedQuantity(Math.max(0, globalProduct.getBookedQuantity() - bookedDelta));

                productDAO.setSoldQuantity(productDAO.getSoldQuantity() + bookedDelta);
                productDAO.setBookedQuantity(0);
            }

            if (action == ReservationAction.WAIT_FOR_PAYMENT) {
                if (productDAO.getBookedQuantity() > 0) {
                    int bookedDelta = productDAO.getBookedQuantity();
                    globalProduct.setSoldQuantity(globalProduct.getSoldQuantity() + bookedDelta);
                    globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() + bookedDelta);
                    globalProduct.setBookedQuantity(Math.max(0, globalProduct.getBookedQuantity() - bookedDelta));

                    productDAO.setSoldQuantity(productDAO.getSoldQuantity() + bookedDelta);
                    productDAO.setBookedQuantity(0);
                } else {
                    int toBookDelta = productDAO.getQuantityToBook();
                    globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() - toBookDelta);
                    globalProduct.setSoldQuantity(globalProduct.getSoldQuantity() + toBookDelta);
                    globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() + toBookDelta);

                    productDAO.setSoldQuantity(productDAO.getSoldQuantity() + toBookDelta);
                    productDAO.setQuantityToBook(0);
                }
            }

            if (action == ReservationAction.CANCEL) {
                int bookedDelta = productDAO.getBookedQuantity();
                int soldDelta = productDAO.getSoldQuantity();
                int toBookDelta = productDAO.getQuantityToBook();

                globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() + bookedDelta + soldDelta);
                globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() - soldDelta);
                globalProduct.setSoldQuantity(Math.max(0, globalProduct.getSoldQuantity() - soldDelta));
                globalProduct.setBookedQuantity(Math.max(0, globalProduct.getBookedQuantity() - bookedDelta));

                productDAO.setSoldQuantity(0);
                productDAO.setBookedQuantity(0);
                productDAO.setQuantityToBook(0);
            }

            if (action == ReservationAction.RETURN_FROM_LENDING) {
                int bookedDelta = productDAO.getBookedQuantity();
                int soldDelta = productDAO.getSoldQuantity();

                globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() + bookedDelta + soldDelta);
                globalProduct.setBookedQuantity(Math.max(0, globalProduct.getBookedQuantity() - bookedDelta));

                if (soldDelta > 0) {
                    globalProduct.setSoldQuantity(Math.max(0, globalProduct.getSoldQuantity() - soldDelta));
                    globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() - soldDelta);
                }
                // Fix inconsistent state: globally SOLD but reservation shows bookedQuantity without soldQuantity
                // This happens when a LENT reservation was accidentally marked as sold and then partially restored
                if (globalProduct.getStatus().equals(ProductStatus.SOLD) && bookedDelta > 0 && soldDelta == 0) {
                    globalProduct.setSoldQuantity(Math.max(0, globalProduct.getSoldQuantity() - bookedDelta));
                    globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() - bookedDelta);
                }

                productDAO.setBookedQuantity(0);
                productDAO.setSoldQuantity(0);
                // Preserve as quantityToBook so LEND can re-book if reservation is re-lent
                productDAO.setQuantityToBook(bookedDelta + soldDelta);
            }

            if (action == ReservationAction.RETURN) {
                int soldDelta = productDAO.getSoldQuantity();
                if (soldDelta > 0) {
                    // Restore sold pieces back to booked (reservation goes back to CONFIRMED state)
                    globalProduct.setNumberOfSoldPieces(globalProduct.getNumberOfSoldPieces() - soldDelta);
                    globalProduct.setSoldQuantity(Math.max(0, globalProduct.getSoldQuantity() - soldDelta));
                    globalProduct.setBookedQuantity(globalProduct.getBookedQuantity() + soldDelta);
                    productDAO.setBookedQuantity(productDAO.getBookedQuantity() + soldDelta);
                    productDAO.setSoldQuantity(0);
                }
                // Restore pieces that were set as quantityToBook by RETURN_FROM_LENDING (LENT → RESOLVED path)
                int qtyToBook = productDAO.getQuantityToBook();
                if (qtyToBook > 0) {
                    globalProduct.setNumberOfPieces(Math.max(0, globalProduct.getNumberOfPieces() - qtyToBook));
                    globalProduct.setBookedQuantity(globalProduct.getBookedQuantity() + qtyToBook);
                    productDAO.setBookedQuantity(productDAO.getBookedQuantity() + qtyToBook);
                    productDAO.setQuantityToBook(0);
                }
            }

            // When re-lending after RETURN_FROM_LENDING, quantityToBook is set but products are not confirmed yet
            if (action == ReservationAction.LEND && productDAO.getQuantityToBook() > 0) {
                int qty = productDAO.getQuantityToBook();
                globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() - qty);
                globalProduct.setBookedQuantity(globalProduct.getBookedQuantity() + qty);
                productDAO.setBookedQuantity(productDAO.getBookedQuantity() + qty);
                productDAO.setQuantityToBook(0);
            }

            if (action == ReservationAction.CONFIRM) {
                if (globalProduct.getNumberOfPieces() >= productDAO.getQuantityToBook()) {
                    globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() - productDAO.getQuantityToBook());
                    globalProduct.setBookedQuantity(globalProduct.getBookedQuantity() + productDAO.getQuantityToBook());
                    productDAO.setBookedQuantity(productDAO.getBookedQuantity() + productDAO.getQuantityToBook());
                    productDAO.setQuantityToBook(0);
                    productDAO.setPrice(globalProduct.getPrice());
                    productDAO.setDiscountedPrice(globalProduct.getDiscountedPrice());
                } else {
                    throw new ReservationException(HttpStatus.BAD_REQUEST, "Nedostatek kusů na skladě pro produkt: " + globalProduct.getCustomId());
                }
            }

            if (globalProduct.getNumberOfPieces() == 0) {
                globalProduct.setStatus(ProductStatus.BOOKED);
            } else {
                globalProduct.setStatus(globalProduct.getDiscountedPrice() != null ? ProductStatus.DISCOUNTED : ProductStatus.FOR_SALE);
            }

            if (action != ReservationAction.CANCEL && action != ReservationAction.RETURN_FROM_LENDING && action != ReservationAction.CONFIRM) {
                boolean allPiecesCommitted = globalProduct.getNumberOfPieces() == 0
                        && (globalProduct.getBookedQuantity() == 0 || action == ReservationAction.LEND);
                if (allPiecesCommitted) {
                    globalProduct.setStatus(getProductStatusByReservationStatus(action));
                }
            }
            productDAO.setStatus(globalProduct.getStatus());
            productRepository.save(globalProduct);
        }
    }

    @Override
    public void checkExpirationComingReservations() {
        ZoneId pragueZone = ZoneId.of("Europe/Prague");
        LocalDate tomorrow = LocalDate.now(pragueZone).plusDays(1);
        Instant start = tomorrow.atStartOfDay(pragueZone).toInstant();
        Instant end = tomorrow.plusDays(1).atStartOfDay(pragueZone).toInstant();

        List<ReservationDAO> expiringReservations = reservationRepository.findReservationsExpiringTomorow(start, end);
        logger.info("Found expiring reservations: {}", expiringReservations.size());

        expiringReservations.forEach(reservationDAO ->
                                         emailService.sendReservationExpirationReminderEmail(
                                             reservationDAO.getEmail(),
                                             reservationDAO.getProducts().stream()
                                                 .map(productService::convertEntityToDTO)
                                                 .toList()
                                         ));
    }

    @Override
    public Reservation createNewReservation(Reservation reservation, boolean sendEmail) {
        var unavailableProducts = getUnavailableProductCustomIds(reservation);
        if (!unavailableProducts.isEmpty()) {
            throw new ReservationException(HttpStatus.CONFLICT, "Nedostupné produkty: " + String.join(",", unavailableProducts));
        }

        // Stock pre-check only for CONFIRMED/LENT — those paths decrement stock.
        // NEW reservations are customer requests reviewed by admin; stock is not
        // touched until confirmation, so we skip the check here.
        if (reservation.getStatus() == ReservationStatus.CONFIRMED || reservation.getStatus() == ReservationStatus.LENT) {
            reservation.getProducts().forEach(product -> {
                ProductDAO globalProduct = productRepository.findByCustomId(product.getCustomId());
                if (globalProduct == null) {
                    throw new ReservationException(HttpStatus.NOT_FOUND, "Produkt nenalezen: " + product.getCustomId());
                }
                if (product.getQuantityToBook() > globalProduct.getNumberOfPieces()) {
                    throw new ReservationException(HttpStatus.BAD_REQUEST, "Nelze rezervovat více kusů než je skladem: " + product.getCustomId());
                }
            });
        }

        customerService.createCustomer(new CustomerDTO(null, reservation.getName(),
                                                       reservation.getSurname(), reservation.getEmail().toLowerCase(), reservation.getPhone(), null));
        if (reservation.getStatus() == ReservationStatus.CONFIRMED || reservation.getStatus() == ReservationStatus.LENT) {
            reservation.getProducts().forEach(product -> {
                ProductDAO globalProduct = productRepository.findById(product.getId())
                    .orElseThrow(() -> new ReservationException(HttpStatus.NOT_FOUND, "Product not found: " + product.getCustomId()));

                if (product.getQuantityToBook() <= globalProduct.getNumberOfPieces()) {
                    globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() - product.getQuantityToBook());
                    globalProduct.setBookedQuantity(globalProduct.getBookedQuantity() + product.getQuantityToBook());

                    product.setBookedQuantity(product.getQuantityToBook());
                    product.setNumberOfPieces(globalProduct.getNumberOfPieces());
                    product.setQuantityToBook(0);
                    product.setPrice(globalProduct.getPrice());
                    product.setDiscountedPrice(globalProduct.getDiscountedPrice());

                    if (globalProduct.getNumberOfPieces() == 0) {
                        globalProduct.setStatus(
                            reservation.getStatus() == ReservationStatus.CONFIRMED ? ProductStatus.BOOKED : ProductStatus.LENT);
                    } else {
                        globalProduct.setStatus(globalProduct.getDiscountedPrice() != null ? ProductStatus.DISCOUNTED : ProductStatus.FOR_SALE);
                    }
                    product.setStatus(globalProduct.getStatus());
                    productRepository.save(globalProduct);
                } else {
                    throw new ReservationException(HttpStatus.BAD_REQUEST, "Nedostatek kusů na skladě: " + product.getCustomId());
                }
            });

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

            List<String> productIds = dao.getProducts().stream().map(ProductDAO::getId).toList();

            reservation.getProducts().forEach(product -> {
                Optional<ProductDAO> existingProduct = dao.getProducts().stream()
                    .filter(p -> p.getId().equals(product.getId()))
                    .findFirst();

                if (existingProduct.isPresent()) {
                    ProductDAO ep = existingProduct.get();
                    int newQuantity = ep.getQuantityToBook() + product.getQuantityToBook();
                    ProductDAO globalProduct = productRepository.findById(ep.getId())
                        .orElseThrow(() -> new ReservationException(HttpStatus.NOT_FOUND, "Produkt nenalezen: " + ep.getCustomId()));
                    if (newQuantity > globalProduct.getNumberOfPieces()) {
                        throw new ReservationException(HttpStatus.BAD_REQUEST,
                            "Nelze rezervovat více kusů než je skladem: " + ep.getCustomId());
                    }
                    ep.setQuantityToBook(newQuantity);
                } else {
                    dao.getProducts().add(productService.convertDTOtoEntity(product));
                }
            });

            finalReservation = reservationMapper.toDTO(dao);
        } else {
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
            .map(product -> {
                String customId = product.getCustomId();
                ProductDAO found = productRepository.findByCustomId(customId);
                if (found == null) {
                    // Produkt není v aktivních — je archivovaný nebo neexistuje
                    return customId;
                }
                if (found.getStatus() == ProductStatus.BOOKED
                    || found.getStatus() == ProductStatus.SOLD
                    || found.getStatus() == ProductStatus.WITHDRAWN
                    || found.getStatus() == ProductStatus.LENT) {
                    return customId;
                }
                return null;
            })
            .filter(Objects::nonNull)
            .toList();
    }

    @Override
    public Reservation addProducts(String id, List<Product> products) {
        ReservationDAO dao = reservationRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));

        for (Product productDTO : products) {
            ProductDAO globalProduct = productRepository.findById(productDTO.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found: " + productDTO.getCustomId()));

            ProductDAO reservationProduct = productService.convertDTOtoEntity(productDTO);
            dao.getProducts().add(reservationProduct);

            if (dao.getStatus() == ReservationStatus.CONFIRMED || dao.getStatus() == ReservationStatus.PAID || dao.getStatus() == ReservationStatus.LENT) {
                int quantityToBook = productDTO.getQuantityToBook() > 0 ? productDTO.getQuantityToBook() : 1;

                if (globalProduct.getNumberOfPieces() >= quantityToBook) {
                    globalProduct.setNumberOfPieces(globalProduct.getNumberOfPieces() - quantityToBook);
                    globalProduct.setBookedQuantity(globalProduct.getBookedQuantity() + quantityToBook);
                    reservationProduct.setBookedQuantity(reservationProduct.getBookedQuantity() + quantityToBook);
                    reservationProduct.setQuantityToBook(0);

                    if (globalProduct.getNumberOfPieces() == 0) {
                        ProductStatus newStatus = dao.getStatus() == ReservationStatus.PAID ? ProductStatus.SOLD
                                : dao.getStatus() == ReservationStatus.LENT ? ProductStatus.LENT
                                : ProductStatus.BOOKED;
                        globalProduct.setStatus(newStatus);
                    } else {
                        globalProduct.setStatus(globalProduct.getDiscountedPrice() != null ? ProductStatus.DISCOUNTED : ProductStatus.FOR_SALE);
                    }
                    productRepository.save(globalProduct);
                } else {
                    throw new ReservationException(HttpStatus.BAD_REQUEST, "Nedostatek kusů na skladě pro produkt: " + globalProduct.getCustomId());
                }
            }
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

        dao.setNote(reservation.getNote());
        dao.setCustomerNote(reservation.getCustomerNote());
        if (reservation.getEndOfReservation() != null) {
            dao.setEndOfReservation(toStartOfDayPrague(reservation.getEndOfReservation()));
        }
        removeUnavailableProducts(reservation, dao);
        reservationRepository.save(dao);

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
                reservation.getProducts().stream().filter(p -> p.getId().equals(productId)).findFirst().ifPresent(productDAO -> {
                    if (reservation.getStatus() == ReservationStatus.CONFIRMED || reservation.getStatus() == ReservationStatus.LENT) {
                        ProductDAO freshProduct = productRepository.findById(productId)
                            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));

                        if (freshProduct.getNumberOfPieces() > 0) {
                            freshProduct.setNumberOfPieces(freshProduct.getNumberOfPieces() - 1);
                            freshProduct.setBookedQuantity(freshProduct.getBookedQuantity() + 1);
                            productDAO.setNumberOfPieces(freshProduct.getNumberOfPieces());
                            productDAO.setBookedQuantity(productDAO.getBookedQuantity() + 1);

                            if (freshProduct.getNumberOfPieces() == 0) {
                                freshProduct.setStatus(reservation.getStatus() == ReservationStatus.CONFIRMED ? ProductStatus.BOOKED : ProductStatus.LENT);
                                productDAO.setStatus(freshProduct.getStatus());
                            }
                            productRepository.save(freshProduct);
                        } else {
                            throw new ReservationException(HttpStatus.BAD_REQUEST, "Nedostatek kusů na skladě");
                        }
                    } else if (reservation.getStatus() == ReservationStatus.NEW) {
                        ProductDAO freshProduct = productRepository.findById(productId)
                            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));

                        if (freshProduct.getNumberOfPieces() > productDAO.getQuantityToBook()) {
                            productDAO.setQuantityToBook(productDAO.getQuantityToBook() + 1);
                        } else {
                            throw new ReservationException(HttpStatus.BAD_REQUEST, "Nedostatek kusů na skladě");
                        }
                    }
                });
            }
            case MINUS -> {
                reservation.getProducts().stream().filter(p -> p.getId().equals(productId)).findFirst().ifPresent(productDAO -> {
                    if (reservation.getStatus() == ReservationStatus.CONFIRMED || reservation.getStatus() == ReservationStatus.LENT) {
                        if (productDAO.getBookedQuantity() > 0) {
                            ProductDAO freshProduct = productRepository.findById(productId)
                                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));

                            freshProduct.setNumberOfPieces(freshProduct.getNumberOfPieces() + 1);
                            freshProduct.setBookedQuantity(Math.max(0, freshProduct.getBookedQuantity() - 1));
                            productDAO.setNumberOfPieces(freshProduct.getNumberOfPieces());
                            productDAO.setBookedQuantity(productDAO.getBookedQuantity() - 1);

                            if (freshProduct.getNumberOfPieces() > 0 && (freshProduct.getStatus() == ProductStatus.BOOKED || freshProduct.getStatus() == ProductStatus.LENT)) {
                                freshProduct.setStatus(freshProduct.getDiscountedPrice() != null ? ProductStatus.DISCOUNTED : ProductStatus.FOR_SALE);
                                productDAO.setStatus(freshProduct.getStatus());
                            }
                            productRepository.save(freshProduct);
                        }
                    } else if (reservation.getStatus() == ReservationStatus.NEW) {
                        if (productDAO.getQuantityToBook() > 0) {
                            productDAO.setQuantityToBook(productDAO.getQuantityToBook() - 1);
                        }
                    }
                });
            }
        }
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

    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");

    private Instant toStartOfDayPrague(Instant instant) {
        return instant.atZone(PRAGUE).toLocalDate().atStartOfDay(PRAGUE).toInstant();
    }
}