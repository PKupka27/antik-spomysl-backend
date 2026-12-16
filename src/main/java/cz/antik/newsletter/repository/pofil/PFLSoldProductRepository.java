package cz.antik.newsletter.repository.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import lombok.RequiredArgsConstructor;

/**
 * Read-only dotaz pro admin záložku „Prodané“: produkty v {@code pflProducts} prodané přes objednávku
 * ({@code adminStatus=SOLD} a {@code soldAt != null}). SOLD kusy bez {@code soldAt} (historicky
 * označené bez objednávky) se nevrací. Nikdy nečte ani nezapisuje {@code pflArchivedProducts}.
 */
@Repository
@RequiredArgsConstructor
public class PFLSoldProductRepository {

    private final MongoTemplate mongoTemplate;

    public Page<PFLProductDAO> search(String query, Pageable pageable) {
        Criteria c = Criteria.where("adminStatus").is("SOLD").and("soldAt").ne(null);

        if (query != null && !query.isBlank()) {
            String trimmed = query.trim();
            String rx = PFLSearchRegex.build(trimmed);
            if (trimmed.matches("\\d{1,9}")) {
                int num = Integer.parseInt(trimmed);
                c = new Criteria().andOperator(c, new Criteria().orOperator(
                    Criteria.where("ident").is(num),
                    Criteria.where("pofilId").is(num),
                    Criteria.where("title").regex(rx, "i"),
                    Criteria.where("description").regex(rx, "i")
                ));
            } else {
                c = new Criteria().andOperator(c, new Criteria().orOperator(
                    Criteria.where("title").regex(rx, "i"),
                    Criteria.where("description").regex(rx, "i")
                ));
            }
        }

        Query q = new Query(c);
        long total = mongoTemplate.count(q, PFLProductDAO.class);

        // Stabilní řazení: nejnovější prodej nahoře, při shodě soldAt podle pofilId.
        q.with(Sort.by(Sort.Order.desc("soldAt"), Sort.Order.desc("pofilId")));
        q.skip((long) pageable.getPageNumber() * pageable.getPageSize());
        q.limit(pageable.getPageSize());
        q.fields().include("pofilId", "ident", "title", "price", "priceCzk", "imageFrontUrl", "soldAt",
            "adminStatus", "stock", "soldOrderNumber", "reservedOrders");

        List<PFLProductDAO> data = mongoTemplate.find(q, PFLProductDAO.class);
        return new PageImpl<>(data, pageable, total);
    }
}
