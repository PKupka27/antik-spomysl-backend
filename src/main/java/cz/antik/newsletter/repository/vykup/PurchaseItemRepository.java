package cz.antik.newsletter.repository.vykup;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.vykup.dao.PurchaseItemDAO;

public interface PurchaseItemRepository extends MongoRepository<PurchaseItemDAO, String> {

    /** Aktivní (neodebrané) položky příjemky podle itemId vzestupně. */
    List<PurchaseItemDAO> findByDocumentIdAndDeletedAtIsNullOrderByItemIdAsc(String documentId);

    Optional<PurchaseItemDAO> findByIdAndDocumentIdAndDeletedAtIsNull(String id, String documentId);
}
