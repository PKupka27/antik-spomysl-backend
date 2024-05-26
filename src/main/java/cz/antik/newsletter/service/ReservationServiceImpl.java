package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.ERole;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.ReservationAction;
import cz.antik.newsletter.model.ReservationDAO;
import cz.antik.newsletter.model.ReservationStatus;
import cz.antik.newsletter.model.Role;
import cz.antik.newsletter.repository.ReservationRepository;

@Service
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;

    private ProductService productService;

    private EmailService emailService;

    private ModelMapper modelMapper;

    @Autowired
    public ReservationServiceImpl(cz.antik.newsletter.repository.ReservationRepository reservationRepository, ProductService productService,
                                  EmailService emailService, ModelMapper modelMapper) {
        this.reservationRepository = reservationRepository;
        this.productService = productService;
        this.emailService = emailService;
        this.modelMapper = modelMapper;
    }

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
    public Reservation changeReservationStatus(Reservation reservation, ReservationAction action) {
        Optional<ReservationDAO> reservationDAO = reservationRepository.findById(reservation.getId());
        ReservationStatus lastStatus = reservationDAO.get().getStatus();

        if (reservationDAO.isPresent()) {
            ReservationDAO dao = reservationDAO.get();

            if(action == ReservationAction.EDIT) {
                dao.setEndOfReservation(reservation.getEndOfReservation());
                dao.setNote(reservation.getNote());
                return convertEntityToDTO(reservationRepository.save(dao));
            }

            if(dao.getStatus() != ReservationStatus.NEW && action == ReservationAction.CONFIRM) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Any other reservation than new cannot be confirmed");
            }

            if(action == ReservationAction.CONFIRM) {
                dao.setNote(reservation.getNote());
                dao.setEndOfReservation(reservation.getEndOfReservation());
                dao.getProducts().removeAll(reservation.getUnavailableProducts());
            }

            if(action == ReservationAction.CONFIRM || action == ReservationAction.CANCEL || action == ReservationAction.COMPLETE || action == ReservationAction.PAID) {
                List<Product> updateProducts = productService.saveProducts(dao.getProducts().stream().map(product -> {
                    if (!product.getStatus().equals(ReservationStatus.SOLD)) {
                        product.setStatus(getProductStatusByReservationStatus(action));
                    }
                    return product;
                }).collect(Collectors.toList()));
                dao.setProducts(updateProducts);
            }

            // get res status
            dao.setStatus(getReservationStatusByReservationStatus(action));

            if(action == ReservationAction.WAIT_FOR_PAYMENT) {
                LocalDate newExpirationDate = LocalDate.now().plusDays(4);
                dao.setEndOfReservation(newExpirationDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
            }

            Reservation resultRes = convertEntityToDTO(reservationRepository.save(dao));

            // send email about cancellation
            if(action == ReservationAction.CANCEL) {
                if(lastStatus.equals(ReservationStatus.NEW)) {
                    emailService.sendProductsNotAvailableEmail(resultRes);
                } else {
                    emailService.sendReservationCancelledEmail(resultRes.getEmail());
                }
            }

            // send email about payment information
            if(action == ReservationAction.WAIT_FOR_PAYMENT) {
                emailService.sendPaymentInfoEmail(resultRes);
            }

            if(action == ReservationAction.CONFIRM) {
                resultRes.setUnavailableProducts(reservation.getUnavailableProducts());
                emailService.sendReservationConfirmationEmail(resultRes);
            }
            return resultRes;
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Reservation not found");
        }
    }

    @Override
    public void checkExpirationComingReservations() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        Instant startOfTomorrow = tomorrow.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant endOfTomorrow = tomorrow.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

        reservationRepository.findReservationsExpiringTomorow(startOfTomorrow, endOfTomorrow).forEach(reservationDAO -> {
            emailService.sendReservationExpirationReminderEmail(reservationDAO.getEmail());
        });
    }

    @Override
    public Reservation createNewReservation(Reservation reservation) {
        if(reservation.getStatus() == ReservationStatus.CONFIRMED) {
            List<Product> updateProducts = productService.saveProducts(reservation.getProducts().stream().map(product -> {
                product.setStatus(ProductStatus.BOOKED);
                return product;
            }).collect(Collectors.toList()));
            reservation.setProducts(updateProducts);
            return convertEntityToDTO(reservationRepository.save(convertDTOtoEntity(reservation)));
        }
        Optional<ReservationDAO> existingReservation = reservationRepository.findByEmailAndStatus(reservation.getEmail(), ReservationStatus.NEW);
        if(existingReservation.isPresent() ) {
            ReservationDAO reservationDAO = existingReservation.get();
            reservationDAO.setMessage(reservationDAO.getMessage() + "\n" + reservation.getMessage());

            List<String> productIds = reservationDAO.getProducts().stream()
                .map(product -> product.getId()).collect(Collectors.toList());

            List<Product> productsToAdd = reservation.getProducts().stream()
                .filter(product -> !productIds.contains(product.getId())).collect(Collectors.toList());
            if(!productsToAdd.isEmpty()) {
                reservationDAO.getProducts().addAll(productsToAdd);
            }
            return convertEntityToDTO(reservationRepository.save(reservationDAO));
        } else {
            return convertEntityToDTO(reservationRepository.save(convertDTOtoEntity(reservation)));
        }
    }

    private ProductStatus getProductStatusByReservationStatus(ReservationAction reservationAction) {
        switch (reservationAction) {
            case CONFIRM:
                return ProductStatus.BOOKED;
            case CANCEL:
                return ProductStatus.FOR_SALE;
            case COMPLETE:
            case PAID:
                return ProductStatus.SOLD;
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
            case PAID:
                return ReservationStatus.PAID;
            case ARCHIVE:
                return ReservationStatus.RESOLVED;
            default:
                throw new ApiException(HttpStatus.NOT_FOUND, "Only for specific action can be reservaiton changed");
        }
    }

    private Reservation convertEntityToDTO(ReservationDAO reservationDAO) {
        Reservation dto = modelMapper.map(reservationDAO, Reservation.class);
        return dto;
    }

    private ReservationDAO convertDTOtoEntity(Reservation reservation) {
        ReservationDAO dao = modelMapper.map(reservation, ReservationDAO.class);
        return dao;
    }
}
