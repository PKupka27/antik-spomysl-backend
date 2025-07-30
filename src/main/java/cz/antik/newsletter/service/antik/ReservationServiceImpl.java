package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationAction;
import cz.antik.newsletter.model.antik.ReservationDAO;
import cz.antik.newsletter.model.antik.ReservationStatus;
import cz.antik.newsletter.model.mappers.ReservationMapper;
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

    @Override
    public List<Reservation> getAllReservations(List<ReservationStatus> reservationStatuses) {
        return reservationRepository.findBystatusesIn(reservationStatuses).stream().map(reservationDAO -> convertEntityToDTO(reservationDAO)).collect(Collectors.toList());
    }

    @Override
    public Reservation saveReservation(Reservation reservation) {
        ReservationDAO reservationDao = reservationRepository.save(convertDTOtoEntity(reservation));
        return convertEntityToDTO(reservationDao);
    }

    @Override
    public Reservation changeReservationStatus(Reservation reservation, ReservationAction action, boolean sendConfirmationEmail) {
        logger.info("Changing reservation status for reservation with id {}", reservation.getId());

        Optional<ReservationDAO> reservationDAO = reservationRepository.findById(reservation.getId());
        ReservationStatus lastStatus = reservationDAO.get().getStatus();

        if (reservationDAO.isPresent()) {
            ReservationDAO dao = reservationDAO.get();

            if(action == ReservationAction.EDIT) {
                logger.info("Changing note and ed of reservation date for reservation with id {}", reservation.getId());
                dao.setEndOfReservation(reservation.getEndOfReservation());
                dao.setNote(reservation.getNote());
                dao.setCustomerNote(reservation.getCustomerNote());
                if(reservation.getUnavailableProducts() != null && !reservation.getUnavailableProducts().isEmpty()) {
                    dao.getProducts().removeAll(reservation.getUnavailableProducts().stream().map(product -> productService.convertDTOtoEntity(product)).collect(
                        Collectors.toList()));
                    if(dao.getStatus() != ReservationStatus.PAID) {
                        productService.saveProducts(reservation.getUnavailableProducts().stream()
                                                        .map(product -> {
                                                            product.setStatus(ProductStatus.FOR_SALE);
                                                            return product;
                                                        }).collect(Collectors.toList()));
                    }

                }
                var resultRes = convertEntityToDTO(reservationRepository.save(dao));

                if(sendConfirmationEmail && dao.getStatus() != ReservationStatus.PAID) {
                    emailService.sendReservationConfirmationEmail(resultRes);
                }
                return resultRes;
            }

            if(dao.getStatus() != ReservationStatus.NEW && (action == ReservationAction.CONFIRM && action == ReservationAction.LEND)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Any other reservation than new cannot be confirmed");
            }

            if(action == ReservationAction.CONFIRM || action == ReservationAction.RETURN || action == ReservationAction.LEND) {
                logger.info("Confirming reservation with id {}", reservation.getId());
                dao.setNote(reservation.getNote());
                dao.setCustomerNote(reservation.getCustomerNote());
                if(reservation.getEndOfReservation() != null) {
                    dao.setEndOfReservation(reservation.getEndOfReservation().plus(10, ChronoUnit.HOURS));
                }
                dao.getProducts().removeAll(reservation.getUnavailableProducts().stream().map(product -> productService.convertDTOtoEntity(product)).collect(
                    Collectors.toList()));
            }

            if(action == ReservationAction.CONFIRM
               || action == ReservationAction.CANCEL
               || action == ReservationAction.COMPLETE
               || action == ReservationAction.LEND
               || action == ReservationAction.RETURN_FROM_LENDING
               || action == ReservationAction.RETURN
               || action == ReservationAction.PAID) {
                var changedProducts = reservation.getProducts().stream()
                    .filter(Objects::nonNull)
                    .map(product -> {
                    if (!product.getStatus().equals(ReservationStatus.SOLD)) {
                        if( action == ReservationAction.CANCEL && product.getDiscountedPrice() != null) {
                            product.setStatus(ProductStatus.DISCOUNTED);
                        } else {
                            product.setStatus(getProductStatusByReservationStatus(action));
                        }
                    }
                    return product;
                }).collect(Collectors.toList());


                List<Product> updateProducts = productService.saveProducts(changedProducts);
                dao.setProducts(updateProducts.stream().map(product -> productService.convertDTOtoEntity(product)).collect(Collectors.toList()));
            }

            logger.info("Changing status of reservation with id {}", reservation.getId());
            dao.setStatus(getReservationStatusByReservationStatus(action));

            if(action == ReservationAction.WAIT_FOR_PAYMENT) {
                logger.info("Setting expiration date for 4 more days reservation with id {}", dao.getId());
                LocalDate newExpirationDate = LocalDate.now().plusDays(4);
                dao.setEndOfReservation(newExpirationDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
                dao.setTransportPrice(reservation.getTransportPrice());
            }

            logger.info("Saving reservation with id {}");

            Reservation resultRes = convertEntityToDTO(reservationRepository.save(dao));

            if(sendConfirmationEmail) {
                // send email about cancellation
                if(action == ReservationAction.CANCEL) {
                    logger.info("Cancelling reservation with id {}");
                    if(lastStatus.equals(ReservationStatus.NEW)) {
                        emailService.sendProductsNotAvailableEmail(resultRes);
                    } else {
                        emailService.sendReservationCancelledEmail(resultRes.getEmail(),resultRes.getProducts());
                    }
                }

                // send email about payment information
                if(action == ReservationAction.WAIT_FOR_PAYMENT) {
                    logger.info("Sending email with payment details to {}", resultRes.getEmail());
                    emailService.sendPaymentInfoEmail(resultRes);
                }
            }

            if(action == ReservationAction.CONFIRM || action == ReservationAction.RETURN || action == ReservationAction.LEND ) {
                resultRes.setUnavailableProducts(reservation.getUnavailableProducts());
                if(sendConfirmationEmail) {
                    emailService.sendReservationConfirmationEmail(resultRes);
                }
            }
            logger.info("Changing reservation status for reservation with id {} completed", reservation.getId());
            return resultRes;
        } else {
            logger.info("Reservation with id {} does not exist", reservation.getId());
            throw new ApiException(HttpStatus.NOT_FOUND, "Reservation not found");
        }
    }

    @Override
    public void checkExpirationComingReservations() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        Instant startOfTomorrow = tomorrow.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant endOfTomorrow = tomorrow.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

        var expiringReservations = reservationRepository.findReservationsExpiringTomorow(startOfTomorrow, endOfTomorrow);
        logger.info("Found expiring reservations: {}", expiringReservations.size());

        expiringReservations.forEach(reservationDAO -> {
            emailService.sendReservationExpirationReminderEmail(reservationDAO.getEmail(), reservationDAO.getProducts().stream().map(productDAO -> productService.convertEntityToDTO(productDAO)).collect(
                Collectors.toList()));
        });
    }

    @Override
    public Reservation createNewReservation(Reservation reservation, boolean sendConfirmationEmail) {
        logger.info("Creating new reservation");
        if(reservation.getStatus() == ReservationStatus.CONFIRMED || reservation.getStatus() == ReservationStatus.LENT) {
            logger.info("Reservation came as {} already", reservation.getStatus());
            logger.info("Updating products");
            List<Product> updateProducts = productService.saveProducts(reservation.getProducts().stream().map(product -> {
                logger.info("Setting product {} as booked", product.getCustomId());
                product.setStatus(reservation.getStatus() == ReservationStatus.CONFIRMED ? ProductStatus.BOOKED: ProductStatus.LENT);
                return product;
            }).collect(Collectors.toList()));
            reservation.setProducts(updateProducts);
            var resultReservtaion = convertEntityToDTO(reservationRepository.save(convertDTOtoEntity(reservation)));
            logger.info("Sending email about confirmation");
            if(sendConfirmationEmail) {
                emailService.sendReservationConfirmationEmail(resultReservtaion);
            }
            return resultReservtaion;
        }
        logger.info("Checking if reservation for email {} and status new is already created", reservation.getEmail());
        Optional<ReservationDAO> existingReservation = reservationRepository.findByEmailIgnoreCaseAndStatus(reservation.getEmail(), ReservationStatus.NEW);
        if(existingReservation.isPresent() ) {
            logger.info("Reservation for email {} and status new is already created, adding products and message to existing reservation", reservation.getEmail());
            ReservationDAO reservationDAO = existingReservation.get();
            reservationDAO.setMessage(reservationDAO.getMessage() + "\n" + reservation.getMessage());

            List<String> productIds = reservationDAO.getProducts().stream()
                .map(product -> product.getId()).collect(Collectors.toList());

            List<Product> productsToAdd = reservation.getProducts().stream()
                .filter(product -> !productIds.contains(product.getId())).collect(Collectors.toList());
            if(!productsToAdd.isEmpty()) {
                reservationDAO.getProducts().addAll(productsToAdd.stream().map(product -> productService.convertDTOtoEntity(product)).collect(Collectors.toList()));
            }
            logger.info("Saving existing reservation");
            return convertEntityToDTO(reservationRepository.save(reservationDAO));
        } else {
            logger.info("Saving new reservation");
            return convertEntityToDTO(reservationRepository.save(convertDTOtoEntity(reservation)));
        }
    }

    @Override
    public Reservation addProducts(String id, List<Product> products) {
        ReservationDAO reservation = reservationRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));

        reservation.getProducts().addAll(products.stream().map(p -> productService.convertDTOtoEntity(p)).collect(Collectors.toList()));

        if(reservation.getStatus() == ReservationStatus.CONFIRMED) {
            productService.saveProducts(products.stream().map(product -> {
                product.setStatus(ProductStatus.BOOKED);
                return product;
            }).collect(Collectors.toList()));
        } else if(reservation.getStatus() == ReservationStatus.PAID) {
            productService.saveProducts(products.stream().map(product -> {
                product.setStatus(ProductStatus.SOLD);
                return product;
            }).collect(Collectors.toList()));
        }
        reservation = reservationRepository.save(reservation);
        return convertEntityToDTO(reservation);
    }

    @Override
    public Reservation generateDocument(String id) {
        var foundReservation = reservationRepository.findById(id);
        if (foundReservation.isPresent()) {
            String docUrl;
            var dao = foundReservation.get();
            try {
                docUrl = googleDocsService.createProductCatalog(convertEntityToDTO(dao).getProducts(), prepareDocumentName(dao));
            } catch (Exception e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, String.format("Error while creating product catalog %s", e.getMessage()));
            }
            dao.setGeneratedDocUrl(docUrl);
            return convertEntityToDTO(reservationRepository.save(dao));
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Reservation with id %s not found", id));
        }
    }

    private String prepareDocumentName(ReservationDAO reservationDAO) {
        return String.format("Rezervace pro  %s  %s", reservationDAO.getName(), reservationDAO.getDateCreated().toString());
    }

    private ProductStatus getProductStatusByReservationStatus(ReservationAction reservationAction) {
        switch (reservationAction) {
            case CONFIRM:
            case RETURN:
                return ProductStatus.BOOKED;
            case CANCEL:
            case RETURN_FROM_LENDING:
                return ProductStatus.FOR_SALE;
            case COMPLETE:
            case PAID:
                return ProductStatus.SOLD;
            case LEND:
                return ProductStatus.LENT;
            default:
                throw new ApiException(HttpStatus.NOT_FOUND, "Only for specific action can be product changed");
        }
    }

    private ReservationStatus getReservationStatusByReservationStatus(ReservationAction reservationAction) {
        switch (reservationAction) {
            case CONFIRM:
                return ReservationStatus.CONFIRMED;
            case CANCEL:
                return ReservationStatus.CANCELLED;
            case COMPLETE:
                return ReservationStatus.SOLD;
            case WAIT_FOR_PAYMENT:
                return ReservationStatus.WAITING_FOR_PAYMENT;
            case LEND:
                return ReservationStatus.LENT;
            case PAID:
                return ReservationStatus.PAID;
            case ARCHIVE:
                return ReservationStatus.RESOLVED;
            case RETURN:
                return ReservationStatus.CONFIRMED;
            case RETURN_FROM_LENDING:
                return ReservationStatus.RETURNED;
            default:
                throw new ApiException(HttpStatus.NOT_FOUND, "Only for specific action can be reservaiton changed");
        }
    }

    private Reservation convertEntityToDTO(ReservationDAO reservationDAO) {
        return reservationMapper.toDTO(reservationDAO);
    }

    private ReservationDAO convertDTOtoEntity(Reservation reservation) {
        return reservationMapper.toDAO(reservation);
    }
}