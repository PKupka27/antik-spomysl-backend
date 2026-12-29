package cz.antik.newsletter.controller.vykup;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.vykup.dto.AnalyzePhotoRequest;
import cz.antik.newsletter.model.vykup.dto.CancelRequest;
import cz.antik.newsletter.model.vykup.dto.ConfirmPhotoRequest;
import cz.antik.newsletter.model.vykup.dto.ConfirmSignatureRequest;
import cz.antik.newsletter.model.vykup.dto.CreateDocumentRequest;
import cz.antik.newsletter.model.vykup.dto.FileUrlResponse;
import cz.antik.newsletter.model.vykup.dto.ItemRequest;
import cz.antik.newsletter.model.vykup.dto.PhotoPresignRequest;
import cz.antik.newsletter.model.vykup.dto.PurchaseDocumentDTO;
import cz.antik.newsletter.model.vykup.dto.PurchaseDocumentPageDTO;
import cz.antik.newsletter.model.vykup.dto.PurchaseItemDTO;
import cz.antik.newsletter.model.vykup.dto.SignaturePresignRequest;
import cz.antik.newsletter.model.vykup.dto.UpdateDocumentRequest;
import cz.antik.newsletter.model.vykup.dto.VykupPresignResponse;
import cz.antik.newsletter.service.GeminiService;
import cz.antik.newsletter.service.vykup.VykupDocumentService;
import cz.antik.newsletter.service.vykup.VykupUploadService;
import cz.antik.newsletter.service.vykup.VykupValidationException;

import lombok.RequiredArgsConstructor;

/** Výkupy (příjemky od prodávajících) – jen admin. */
@RestController
@RequestMapping("/api/vykup")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class VykupController {

    private final VykupDocumentService documentService;
    private final VykupUploadService uploadService;

    // ─── Dokumenty ───────────────────────────────────────────────────────────

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseDocumentDTO create(@RequestBody(required = false) CreateDocumentRequest request) {
        return documentService.create(request);
    }

    @GetMapping("/documents")
    public PurchaseDocumentPageDTO list(@RequestParam(required = false) Integer year,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return documentService.list(year, status, page, size);
    }

    @GetMapping("/documents/{id}")
    public PurchaseDocumentDTO get(@PathVariable String id) {
        return documentService.get(id);
    }

    @PutMapping("/documents/{id}")
    public PurchaseDocumentDTO update(@PathVariable String id, @RequestBody UpdateDocumentRequest request) {
        return documentService.updateHeader(id, request);
    }

    @PostMapping("/documents/{id}/complete")
    public PurchaseDocumentDTO complete(@PathVariable String id) {
        return documentService.complete(id);
    }

    @PostMapping("/documents/{id}/cancel")
    public PurchaseDocumentDTO cancel(@PathVariable String id, @RequestBody(required = false) CancelRequest request) {
        return documentService.cancel(id, request);
    }

    // ─── Položky ─────────────────────────────────────────────────────────────

    @PostMapping("/documents/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseItemDTO addItem(@PathVariable String id, @RequestBody(required = false) ItemRequest request) {
        return documentService.addItem(id, request);
    }

    @PutMapping("/documents/{id}/items/{itemRowId}")
    public PurchaseItemDTO updateItem(@PathVariable String id, @PathVariable String itemRowId,
                                      @RequestBody ItemRequest request) {
        return documentService.updateItem(id, itemRowId, request);
    }

    @DeleteMapping("/documents/{id}/items/{itemRowId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(@PathVariable String id, @PathVariable String itemRowId) {
        documentService.deleteItem(id, itemRowId);
    }

    // ─── Fotky položek ───────────────────────────────────────────────────────

    @PostMapping("/documents/{id}/items/{itemRowId}/photos/presign")
    public VykupPresignResponse presignPhoto(@PathVariable String id, @PathVariable String itemRowId,
                                             @RequestBody PhotoPresignRequest request) {
        return uploadService.presignPhoto(id, itemRowId, request.contentType());
    }

    @PostMapping("/documents/{id}/items/{itemRowId}/photos/confirm")
    public PurchaseItemDTO confirmPhoto(@PathVariable String id, @PathVariable String itemRowId,
                                        @RequestBody ConfirmPhotoRequest request) {
        return uploadService.confirmPhoto(id, itemRowId, request.s3Key());
    }

    @DeleteMapping("/documents/{id}/items/{itemRowId}/photos/{n}")
    public PurchaseItemDTO removePhoto(@PathVariable String id, @PathVariable String itemRowId,
                                       @PathVariable int n) {
        return uploadService.removePhoto(id, itemRowId, n);
    }

    // ─── Podpisy ─────────────────────────────────────────────────────────────

    @PostMapping("/documents/{id}/signatures/presign")
    public VykupPresignResponse presignSignature(@PathVariable String id,
                                                 @RequestBody SignaturePresignRequest request) {
        return uploadService.presignSignature(id, request.type(), request.contentType());
    }

    @PostMapping("/documents/{id}/signatures/confirm")
    public PurchaseDocumentDTO confirmSignature(@PathVariable String id,
                                                @RequestBody ConfirmSignatureRequest request) {
        return uploadService.confirmSignature(id, request.type(), request.s3Key());
    }

    // ─── Soubory a AI ────────────────────────────────────────────────────────

    @GetMapping("/files/url")
    public FileUrlResponse fileUrl(@RequestParam String key) {
        return uploadService.presignGet(key);
    }

    @PostMapping("/analyze-photo")
    public GeminiService.PhotoAnalysis analyzePhoto(@RequestBody AnalyzePhotoRequest request) {
        if (request == null) {
            throw new VykupValidationException("Chybí s3Key");
        }
        return uploadService.analyzePhoto(request.s3Key());
    }
}
