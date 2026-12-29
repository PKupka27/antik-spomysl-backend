package cz.antik.newsletter.service.vykup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.vykup.dao.ItemMode;
import cz.antik.newsletter.model.vykup.dao.PaymentMethod;
import cz.antik.newsletter.model.vykup.dao.PurchaseDocumentDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemDAO;
import cz.antik.newsletter.model.vykup.dao.PurchasePayment;
import cz.antik.newsletter.model.vykup.dao.PurchaseSeller;
import cz.antik.newsletter.model.vykup.dao.PurchaseSignature;
import cz.antik.newsletter.model.vykup.dao.PurchaseStatus;
import cz.antik.newsletter.model.vykup.dao.SignatureType;
import cz.antik.newsletter.model.vykup.dao.VatMode;
import cz.antik.newsletter.model.vykup.dto.CancelRequest;
import cz.antik.newsletter.model.vykup.dto.CreateDocumentRequest;
import cz.antik.newsletter.model.vykup.dto.ItemRequest;
import cz.antik.newsletter.model.vykup.dto.PurchaseDocumentDTO;
import cz.antik.newsletter.model.vykup.dto.PurchaseItemDTO;
import cz.antik.newsletter.model.vykup.dto.UpdateDocumentRequest;
import cz.antik.newsletter.repository.vykup.PurchaseDocumentRepository;
import cz.antik.newsletter.repository.vykup.PurchaseItemRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VykupDocumentServiceTest {

    private static final String DOC_ID = "doc1";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-03-10T10:00:00Z"), ZoneId.of("Europe/Prague"));

    private final PurchaseDocumentRepository docRepo = mock(PurchaseDocumentRepository.class);
    private final PurchaseItemRepository itemRepo = mock(PurchaseItemRepository.class);
    private final VykupCounterService counters = mock(VykupCounterService.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final VykupDocumentService service = new VykupDocumentService(docRepo, itemRepo, counters, mongo, CLOCK);

    @BeforeEach
    void noItemsByDefault() {
        when(itemRepo.findByDocumentIdAndDeletedAtIsNullOrderByItemIdAsc(DOC_ID)).thenReturn(List.of());
    }

    // ─── Fixtures ────────────────────────────────────────────────────────────

    private static PurchaseDocumentDAO doc(PurchaseStatus status) {
        return PurchaseDocumentDAO.builder().id(DOC_ID).number("P27001").year(2027).status(status)
                                  .signatures(new ArrayList<>()).build();
    }

    private static PurchaseDocumentDAO completeReady(PaymentMethod method, SignatureType... signed) {
        PurchaseDocumentDAO d = doc(PurchaseStatus.DRAFT);
        d.setSeller(PurchaseSeller.builder().name("Jan Novák").address("Praha 1").idDocumentNumber("123456789").build());
        d.setVatMode(VatMode.PARAGRAPH_90);
        d.setPayment(PurchasePayment.builder().method(method)
                                    .bankAccount(method == PaymentMethod.TRANSFER ? "123/0100" : null).build());
        for (SignatureType t : signed) {
            d.getSignatures().add(PurchaseSignature.builder().type(t).s3Key("k").build());
        }
        return d;
    }

    private static PurchaseItemDAO item(String code, String name, Integer qty, Long price) {
        return PurchaseItemDAO.builder().id("row-" + code).itemId(Integer.parseInt(code)).itemCode(code)
                              .documentId(DOC_ID).name(name).quantity(qty).price(price).mode(ItemMode.STANDARD).build();
    }

    private void stored(PurchaseDocumentDAO d) {
        when(docRepo.findById(DOC_ID)).thenReturn(Optional.of(d));
    }

    private void items(PurchaseItemDAO... items) {
        when(itemRepo.findByDocumentIdAndDeletedAtIsNullOrderByItemIdAsc(DOC_ID)).thenReturn(List.of(items));
    }

    private void docUpdateReturns(PurchaseDocumentDAO result) {
        when(mongo.findAndModify(any(Query.class), any(UpdateDefinition.class), any(FindAndModifyOptions.class),
            eq(PurchaseDocumentDAO.class))).thenReturn(result);
    }

    // ─── Založení a výpis ────────────────────────────────────────────────────

    @Test
    void createAssignsNumberAndStartsAsDraft() {
        when(counters.nextDocumentNumber()).thenReturn(new VykupCounterService.DocumentNumber(2027, "P27001"));
        when(docRepo.save(any(PurchaseDocumentDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseDocumentDTO dto = service.create(new CreateDocumentRequest(null, VatMode.VAT_21));

        assertThat(dto.number()).isEqualTo("P27001");
        assertThat(dto.year()).isEqualTo(2027);
        assertThat(dto.status()).isEqualTo(PurchaseStatus.DRAFT);
        assertThat(dto.vatMode()).isEqualTo(VatMode.VAT_21);
        assertThat(dto.createdAt()).isEqualTo(Instant.parse("2027-03-10T10:00:00Z"));
    }

    @Test
    void missingDocumentIs404() {
        when(docRepo.findById("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get("nope")).isInstanceOf(VykupNotFoundException.class);
    }

    @Test
    void listValidatesPaging() {
        assertThatThrownBy(() -> service.list(null, null, 0, 0)).isInstanceOf(VykupValidationException.class);
        assertThatThrownBy(() -> service.list(null, null, 0, 101)).isInstanceOf(VykupValidationException.class);
        assertThatThrownBy(() -> service.list(null, null, -1, 20)).isInstanceOf(VykupValidationException.class);
        assertThatThrownBy(() -> service.list(null, "XYZ", 0, 20)).isInstanceOf(VykupValidationException.class);
    }

    // ─── Přechody stavů ──────────────────────────────────────────────────────

    @Test
    void editsAreAllowedOnlyInDraft() {
        for (PurchaseStatus s : List.of(PurchaseStatus.COMPLETED, PurchaseStatus.CANCELLED)) {
            stored(doc(s));
            ItemRequest req = new ItemRequest("Váza", null, 1, 100L, null, null, null);
            assertThatThrownBy(() -> service.updateHeader(DOC_ID, new UpdateDocumentRequest(null, null, null)))
                .isInstanceOf(VykupValidationException.class).hasMessageContaining("nelze upravovat");
            assertThatThrownBy(() -> service.addItem(DOC_ID, req))
                .isInstanceOf(VykupValidationException.class);
            assertThatThrownBy(() -> service.updateItem(DOC_ID, "row", req))
                .isInstanceOf(VykupValidationException.class);
            assertThatThrownBy(() -> service.deleteItem(DOC_ID, "row"))
                .isInstanceOf(VykupValidationException.class);
            assertThatThrownBy(() -> service.requireDraft(DOC_ID))
                .isInstanceOf(VykupValidationException.class);
        }
        verify(counters, never()).nextItemId();
    }

    @Test
    void completedCanOnlyBeCancelled() {
        stored(doc(PurchaseStatus.COMPLETED));
        assertThatThrownBy(() -> service.complete(DOC_ID))
            .isInstanceOf(VykupValidationException.class).hasMessageContaining("COMPLETED");

        PurchaseDocumentDAO cancelled = doc(PurchaseStatus.CANCELLED);
        docUpdateReturns(cancelled);
        assertThat(service.cancel(DOC_ID, new CancelRequest("chyba v cenách")).status())
            .isEqualTo(PurchaseStatus.CANCELLED);
    }

    @Test
    void draftCanBeCancelled() {
        stored(doc(PurchaseStatus.DRAFT));
        docUpdateReturns(doc(PurchaseStatus.CANCELLED));
        assertThat(service.cancel(DOC_ID, new CancelRequest("opuštěný koncept")).status())
            .isEqualTo(PurchaseStatus.CANCELLED);
    }

    @Test
    void cancelledIsFinal() {
        stored(doc(PurchaseStatus.CANCELLED));
        assertThatThrownBy(() -> service.cancel(DOC_ID, new CancelRequest("znovu")))
            .isInstanceOf(VykupValidationException.class).hasMessageContaining("stornovaná");
        assertThatThrownBy(() -> service.complete(DOC_ID)).isInstanceOf(VykupValidationException.class);
    }

    @Test
    void cancelRequiresReason() {
        stored(doc(PurchaseStatus.DRAFT));
        assertThatThrownBy(() -> service.cancel(DOC_ID, new CancelRequest("  ")))
            .isInstanceOf(VykupValidationException.class);
        assertThatThrownBy(() -> service.cancel(DOC_ID, null)).isInstanceOf(VykupValidationException.class);
    }

    @Test
    void concurrentTransitionLosesConditionalUpdate() {
        // načteno jako DRAFT, mezitím jiný požadavek dokončil → podmíněný update nic nenajde
        PurchaseDocumentDAO ready = completeReady(PaymentMethod.TRANSFER, SignatureType.SELLER);
        when(docRepo.findById(DOC_ID)).thenReturn(Optional.of(ready), Optional.of(doc(PurchaseStatus.COMPLETED)));
        items(item("00001", "Váza", 1, 100L));
        docUpdateReturns(null);

        assertThatThrownBy(() -> service.complete(DOC_ID))
            .isInstanceOf(VykupValidationException.class).hasMessageContaining("COMPLETED");
    }

    @Test
    void completeSetsStatusAndRecomputesTotal() {
        stored(completeReady(PaymentMethod.CASH, SignatureType.SELLER, SignatureType.CASH_RECEIPT));
        items(item("00001", "Váza", 1, 100L), item("00002", "Talíře", 6, 250L));
        PurchaseDocumentDAO completed = doc(PurchaseStatus.COMPLETED);
        docUpdateReturns(completed);

        assertThat(service.complete(DOC_ID).status()).isEqualTo(PurchaseStatus.COMPLETED);

        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> u = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongo).findAndModify(q.capture(), u.capture(), any(FindAndModifyOptions.class), eq(PurchaseDocumentDAO.class));
        assertThat(q.getValue().getQueryObject().get("status")).isEqualTo(PurchaseStatus.DRAFT);
        var set = (org.bson.Document) u.getValue().getUpdateObject().get("$set");
        assertThat(set.get("status")).isEqualTo(PurchaseStatus.COMPLETED);
        assertThat(set.get("payment.totalAmount")).isEqualTo(350L);
        assertThat(set.get("completedAt")).isEqualTo(Instant.parse("2027-03-10T10:00:00Z"));
    }

    // ─── Validace dokončení ──────────────────────────────────────────────────

    @Test
    void completionOkForTransferWithSellerSignature() {
        assertThat(VykupDocumentService.completionErrors(
            completeReady(PaymentMethod.TRANSFER, SignatureType.SELLER),
            List.of(item("00001", "Váza", 1, 0L)))).isEmpty();
    }

    @Test
    void completionOkForCashWithBothSignatures() {
        assertThat(VykupDocumentService.completionErrors(
            completeReady(PaymentMethod.CASH, SignatureType.SELLER, SignatureType.CASH_RECEIPT),
            List.of(item("00001", "Váza", 1, 100L)))).isEmpty();
    }

    @Test
    void cashNeedsBothSignatures() {
        assertThat(VykupDocumentService.completionErrors(
            completeReady(PaymentMethod.CASH, SignatureType.SELLER), List.of(item("00001", "Váza", 1, 100L))))
            .containsExactly("chybí podpis převzetí hotovosti");
        assertThat(VykupDocumentService.completionErrors(
            completeReady(PaymentMethod.CASH, SignatureType.CASH_RECEIPT), List.of(item("00001", "Váza", 1, 100L))))
            .containsExactly("chybí podpis prodávajícího");
    }

    @Test
    void transferNeedsBankAccountAndSellerSignatureButNotCashReceipt() {
        PurchaseDocumentDAO d = completeReady(PaymentMethod.TRANSFER);
        d.getPayment().setBankAccount(" ");
        assertThat(VykupDocumentService.completionErrors(d, List.of(item("00001", "Váza", 1, 100L))))
            .containsExactly("chybí číslo účtu pro převod", "chybí podpis prodávajícího");
    }

    @Test
    void emptyDraftReportsAllErrorsAtOnce() {
        List<String> errors = VykupDocumentService.completionErrors(doc(PurchaseStatus.DRAFT), List.of());
        assertThat(errors).containsExactly(
            "chybí jméno prodávajícího",
            "chybí adresa prodávajícího",
            "chybí číslo dokladu totožnosti prodávajícího",
            "chybí režim DPH",
            "příjemka nemá žádnou položku",
            "chybí způsob platby");
    }

    @Test
    void invalidItemsAreReported() {
        List<String> errors = VykupDocumentService.completionErrors(
            completeReady(PaymentMethod.TRANSFER, SignatureType.SELLER),
            List.of(item("00001", " ", 0, -1L), item("00002", "Váza", null, null)));
        assertThat(errors).containsExactly(
            "položka 00001: chybí název",
            "položka 00001: počet kusů musí být alespoň 1",
            "položka 00001: chybí cena nebo je záporná",
            "položka 00002: počet kusů musí být alespoň 1",
            "položka 00002: chybí cena nebo je záporná");
    }

    @Test
    void completeReturnsAllErrorsInOneMessage() {
        stored(doc(PurchaseStatus.DRAFT));
        assertThatThrownBy(() -> service.complete(DOC_ID))
            .isInstanceOf(VykupValidationException.class)
            .hasMessageContaining("chybí jméno prodávajícího")
            .hasMessageContaining("příjemka nemá žádnou položku")
            .hasMessageContaining("chybí způsob platby");
        verify(mongo, never()).findAndModify(any(Query.class), any(UpdateDefinition.class),
            any(FindAndModifyOptions.class), eq(PurchaseDocumentDAO.class));
    }

    // ─── Položky ─────────────────────────────────────────────────────────────

    @Test
    void addItemAssignsItemIdAndCode() {
        stored(doc(PurchaseStatus.DRAFT));
        when(counters.nextItemId()).thenReturn(66574);
        when(itemRepo.save(any(PurchaseItemDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseItemDTO dto = service.addItem(DOC_ID,
            new ItemRequest("Krabice hraček", null, 1, 500L, ItemMode.UNOPENED_BOX, 30, true));

        assertThat(dto.itemId()).isEqualTo(66574);
        assertThat(dto.itemCode()).isEqualTo("66574");
        assertThat(dto.documentNumber()).isEqualTo("P27001");
        assertThat(dto.approxQuantity()).isEqualTo(30);
        assertThat(dto.aiSuggested()).isTrue();
    }

    @Test
    void approxQuantityIsDroppedForStandardMode() {
        stored(doc(PurchaseStatus.DRAFT));
        when(counters.nextItemId()).thenReturn(1);
        when(itemRepo.save(any(PurchaseItemDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseItemDTO dto = service.addItem(DOC_ID, new ItemRequest("Váza", null, null, null, null, 30, null));

        assertThat(dto.itemCode()).isEqualTo("00001");
        assertThat(dto.mode()).isEqualTo(ItemMode.STANDARD);
        assertThat(dto.quantity()).isEqualTo(1);
        assertThat(dto.approxQuantity()).isNull();
    }

    @Test
    void invalidItemInputIsRejected() {
        stored(doc(PurchaseStatus.DRAFT));
        assertThatThrownBy(() -> service.addItem(DOC_ID, new ItemRequest("Váza", null, 0, -5L, null, null, null)))
            .isInstanceOf(VykupValidationException.class)
            .hasMessageContaining("počet kusů")
            .hasMessageContaining("záporná");
        verify(counters, never()).nextItemId();
    }
}
