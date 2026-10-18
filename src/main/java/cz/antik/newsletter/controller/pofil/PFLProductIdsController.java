package cz.antik.newsletter.controller.pofil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import lombok.RequiredArgsConstructor;

/**
 * Lehký endpoint pro sitemap: vrací jen pofilId + insertedAt prodejných pohlednic.
 * Stránkuje se rozsahem pofilId (fromId včetně, toId vyjma), max. {@link #MAX_RANGE} ID na dotaz,
 * takže jeden sitemap soubor nikdy nepřekročí limit 50 000 URL.
 */
@RestController
@RequestMapping("/pofil/products/ids")
@RequiredArgsConstructor
public class PFLProductIdsController {

    public static final int MAX_RANGE = 45_000;

    private final MongoTemplate mongoTemplate;

    static Criteria saleable() {
        return Criteria.where("adminStatus").is("FOR_SALE").and("stock").gt(0);
    }

    /** { total, maxPofilId, rangeSize } — FE z toho spočítá počet sitemap souborů. */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> stats() {
        Query q = new Query(saleable());
        long total = mongoTemplate.count(q, PFLProductDAO.class);
        Query maxQ = new Query(saleable()).with(Sort.by(Sort.Direction.DESC, "pofilId")).limit(1);
        maxQ.fields().include("pofilId");
        PFLProductDAO max = mongoTemplate.findOne(maxQ, PFLProductDAO.class);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("total", total);
        r.put("maxPofilId", max != null && max.getPofilId() != null ? max.getPofilId() : 0);
        r.put("rangeSize", MAX_RANGE);
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofHours(1))).body(r);
    }

    /**
     * CDN-safe variant: rozsah v cestě. CloudFront před antik-be.cz cachuje podle cesty a query string
     * ignoruje, takže {@code ?fromId=} varianta s max-age vracela pro všechny rozsahy stejnou odpověď.
     */
    @GetMapping("/range/{fromId}")
    public ResponseEntity<Map<String, Object>> idsByPath(@PathVariable int fromId) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofHours(1)))
            .body(load(fromId, fromId + MAX_RANGE));
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> ids(
        @RequestParam(defaultValue = "0") int fromId,
        @RequestParam(required = false) Integer toId
    ) {
        if (fromId < 0) throw new IllegalArgumentException("fromId must be ≥ 0, got: " + fromId);
        int to = toId != null ? toId : fromId + MAX_RANGE;
        if (to <= fromId || (long) to - fromId > MAX_RANGE) {
            throw new IllegalArgumentException("toId - fromId must be between 1 and " + MAX_RANGE);
        }
        // Query-string varianta se NESMÍ cachovat na CDN (klíč cache = jen cesta)
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(load(fromId, to));
    }

    private Map<String, Object> load(int fromId, int to) {
        if (fromId < 0) throw new IllegalArgumentException("fromId must be ≥ 0, got: " + fromId);
        Query q = new Query(saleable().and("pofilId").gte(fromId).lt(to))
            .with(Sort.by(Sort.Direction.ASC, "pofilId"));
        q.fields().include("pofilId").include("insertedAt");
        List<Map<String, Object>> items = mongoTemplate.find(q, PFLProductDAO.class).stream()
            .map(p -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("pofilId", p.getPofilId());
                m.put("insertedAt", p.getInsertedAt());
                return m;
            })
            .toList();
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("items", items);
        r.put("total", items.size());
        r.put("fromId", fromId);
        r.put("toId", to);
        return r;
    }
}
