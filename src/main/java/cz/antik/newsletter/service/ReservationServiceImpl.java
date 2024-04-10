package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.ReservationDAO;
import cz.antik.newsletter.model.ReservationStatus;

@Service
public class ReservationServiceImpl implements ReservationRepository {

    private final cz.antik.newsletter.repository.ReservationRepository reservationRepository;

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
    public List<Reservation> getAllReservations() {
        return reservationRepository.findAll().stream().map(reservationDAO -> convertEntityToDTO(reservationDAO)).collect(Collectors.toList());
    }

    @Override
    public Reservation saveReservation(Reservation reservation) {
        ReservationDAO reservationDao = reservationRepository.save(convertDTOtoEntity(reservation));
        return convertEntityToDTO(reservationDao);
    }

    @Override
    public Reservation confirmReservation(Reservation reservation) {
        Optional<ReservationDAO> res = reservationRepository.findById(reservation.getId());

        if (res.isPresent()) {
            if(res.get().getStatus() != ReservationStatus.NEW) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Any other reservation than new cannot be confirmed");
            }

            ReservationDAO updateRes = res.get();

            updateRes.setEndOfReservation(reservation.getEndOfReservation());

            List<Product> updateProducts = reservation.getProducts().stream().map(productDAO -> {
                productDAO.setStatus(ProductStatus.BOOKED);
                return productDAO;
            }).collect(Collectors.toList());

            updateRes.setProducts(productService.saveProducts(updateProducts));

            updateRes.setStatus(ReservationStatus.CONFIRMED);

            Reservation resultRes = convertEntityToDTO(reservationRepository.save(updateRes));
            emailService.sendReservationConfirmationEmail(resultRes);
            return resultRes;
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Reservation not found");
        }

    }

    @Override
    public void cancelReservation(String id) {
        Optional<ReservationDAO> reservationDAO = reservationRepository.findById(id);

        if(reservationDAO.isPresent()) {
            if(reservationDAO.get().getStatus() != ReservationStatus.NEW) {
                productService.saveProducts(reservationDAO.get().getProducts().stream().map(product -> {
                    product.setStatus(ProductStatus.FOR_SALE);
                    return product;
                }).collect(Collectors.toList()));
            }
            this.reservationRepository.deleteById(id);
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Reservation not found");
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
