package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.model.pofil.dto.PFLUserDTO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLUserServiceImpl implements PFLUserService {

    private static final Logger logger = LoggerFactory.getLogger(PFLUserServiceImpl.class);

    private final PFLUserRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public PFLUserPageDTO getUsers(int page, int size, String query) {
        Query q = new Query();

        if (query != null && !query.isBlank()) {
            Pattern pattern = Pattern.compile(Pattern.quote(query.trim()), Pattern.CASE_INSENSITIVE);
            q.addCriteria(new Criteria().orOperator(
                Criteria.where("name").regex(pattern),
                Criteria.where("email").regex(pattern),
                Criteria.where("company").regex(pattern),
                Criteria.where("city").regex(pattern)
            ));
        }

        long total = mongoTemplate.count(q, PFLUserDAO.class);

        q.with(Sort.by(Sort.Direction.DESC, "userId"));
        q.with(PageRequest.of(page, size));

        List<PFLUserDTO> items = mongoTemplate.find(q, PFLUserDAO.class).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());

        return PFLUserPageDTO.builder().items(items).total(total).build();
    }

    @Override
    public Optional<PFLUserDTO> getById(int userId) {
        return repository.findById(userId).map(this::toDTO);
    }

    @Override
    public boolean confirmUser(String token) {
        return repository.findByConfirmationToken(token).map(user -> {
            String now = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                .withZone(ZoneId.of("Europe/Prague"))
                .format(Instant.now());
            // Targeted update — only touch activatedAt and confirmationToken to avoid overwriting
            // fields that are not mapped in PFLUserDAO (phone, IČO, fax, etc. from legacy DB).
            mongoTemplate.updateFirst(
                new Query(Criteria.where("_id").is(user.getId())),
                new Update()
                    .set("activatedAt", now)
                    .unset("confirmationToken"),
                PFLUserDAO.class
            );
            logger.info("User {} confirmed registration", user.getId());
            return true;
        }).orElse(false);
    }

    private PFLUserDTO toDTO(PFLUserDAO dao) {
        return PFLUserDTO.builder()
            .id(dao.getId())
            .userId(dao.getUserId())
            .name(dao.getName())
            .company(dao.getCompany())
            .street(dao.getStreet())
            .city(dao.getCity())
            .zip(dao.getZip())
            .countryCode(dao.getCountryCode())
            .country(dao.getCountry())
            .language(dao.getLanguage())
            .currency(dao.getCurrency())
            .deliveryName(dao.getDeliveryName())
            .deliveryStreet(dao.getDeliveryStreet())
            .deliveryCity(dao.getDeliveryCity())
            .deliveryZip(dao.getDeliveryZip())
            .deliveryCountryCode(dao.getDeliveryCountryCode())
            .deliveryCountry(dao.getDeliveryCountry())
            .email(dao.getEmail())
            .registeredAt(dao.getRegisteredAt())
            .activatedAt(dao.getActivatedAt())
            .lastLoginAt(dao.getLastLoginAt())
            .loginCount(dao.getLoginCount())
            .discount(dao.getDiscount())
            .build();
    }
}
