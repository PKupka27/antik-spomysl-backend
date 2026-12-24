package cz.antik.newsletter.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.ByteArrayContent;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.google.api.services.docs.v1.Docs;
import com.google.api.services.docs.v1.model.BatchUpdateDocumentRequest;
import com.google.api.services.docs.v1.model.Dimension;
import com.google.api.services.docs.v1.model.Document;
import com.google.api.services.docs.v1.model.InsertInlineImageRequest;
import com.google.api.services.docs.v1.model.InsertTableRequest;
import com.google.api.services.docs.v1.model.InsertTextRequest;
import com.google.api.services.docs.v1.model.Location;
import com.google.api.services.docs.v1.model.ParagraphStyle;
import com.google.api.services.docs.v1.model.Range;
import com.google.api.services.docs.v1.model.Request;
import com.google.api.services.docs.v1.model.Size;
import com.google.api.services.docs.v1.model.StructuralElement;
import com.google.api.services.docs.v1.model.Table;
import com.google.api.services.docs.v1.model.TableCell;
import com.google.api.services.docs.v1.model.TableRow;
import com.google.api.services.docs.v1.model.TextStyle;
import com.google.api.services.docs.v1.model.UpdateParagraphStyleRequest;
import com.google.api.services.docs.v1.model.UpdateTextStyleRequest;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.Permission;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;

import org.apache.commons.io.IOUtils;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.mappers.ProductMapper;
import cz.antik.newsletter.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.model.mappers.ProductMapper.trim;

@Service
@RequiredArgsConstructor
public class GoogleDocsService {

    private static final String APPLICATION_NAME = "Product Catalog Generator";
    /** Base64-encoded service-account JSON (preferred). */
    private static final String ENV_CREDENTIALS_BASE64 = "GOOGLE_CREDENTIALS_JSON_BASE64";
    /** Path to a service-account JSON file on disk (fallback). */
    private static final String ENV_CREDENTIALS_FILE = "GOOGLE_APPLICATION_CREDENTIALS";

    public String createProductCatalog(List<Product> products, String title) throws Exception {
        GoogleCredentials credentials = loadCredentials();

        Docs docsService = new Docs.Builder(
            GoogleNetHttpTransport.newTrustedTransport(),
            JacksonFactory.getDefaultInstance(),
            new HttpCredentialsAdapter(credentials)
        ).setApplicationName(APPLICATION_NAME).build();

        Drive driveService = new Drive.Builder(
            GoogleNetHttpTransport.newTrustedTransport(),
            JacksonFactory.getDefaultInstance(),
            new HttpCredentialsAdapter(credentials)
        ).setApplicationName(APPLICATION_NAME).build();

        // 1. Create new document
        Document doc = docsService.documents().create(new Document().setTitle(title)).execute();
        String docId = doc.getDocumentId();

        // 2. Insert table
        List<Request> requests = new ArrayList<>();
        requests.add(new Request().setInsertTable(new InsertTableRequest()
                                                      .setRows(products.size())
                                                      .setColumns(2)
                                                      .setLocation(new Location().setIndex(1))));
        docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(requests)).execute();

        // 3. Fill table rows
        for (int i = 0; i < products.size(); i++) {
            Product product = products.get(i);

            Document currentDoc = docsService.documents().get(docId).execute();
            Table table = null;
            for (StructuralElement element : currentDoc.getBody().getContent()) {
                if (element.getTable() != null) {
                    table = element.getTable();
                    break;
                }
            }
            if (table == null || table.getTableRows().size() <= i) {
                continue;
            }

            TableRow row = table.getTableRows().get(i);
            TableCell leftCell = row.getTableCells().get(0);
            TableCell rightCell = row.getTableCells().get(1);

            int leftCellIndex = leftCell.getStartIndex();
            int rightCellIndex = rightCell.getStartIndex();

            List<Request> insertRequests = new ArrayList<>();

            // Text in right cell
            String cellText = buildCellText(product);
            insertRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                               .setText(cellText)
                                                               .setLocation(new Location().setIndex(rightCellIndex + 1))));

            // Image in left cell
            if (product.getProductImageUrl() != null && !product.getProductImageUrl().isBlank()) {
                try (InputStream imageStream = new URL(product.getProductImageUrl()).openStream()) {
                    byte[] imageBytes = IOUtils.toByteArray(imageStream);

                    File imageFile = new File();
                    imageFile.setName("product-img-" + product.getId());
                    imageFile.setMimeType("image/jpeg");

                    ByteArrayContent mediaContent = new ByteArrayContent("image/jpeg", imageBytes);
                    File uploadedImage = driveService.files().create(imageFile, mediaContent)
                        .setFields("id")
                        .execute();

                    Permission permission = new Permission().setType("anyone").setRole("writer");
                    driveService.permissions().create(uploadedImage.getId(), permission).execute();

                    String imageUrl = "https://drive.google.com/uc?id=" + uploadedImage.getId();

                    insertRequests.add(new Request().setInsertInlineImage(new InsertInlineImageRequest()
                                                                              .setUri(imageUrl)
                                                                              .setLocation(new Location().setIndex(leftCellIndex + 1))
                                                                              .setObjectSize(new Size()
                                                                                                 .setHeight(new Dimension().setMagnitude(100.0).setUnit("PT"))
                                                                                                 .setWidth(new Dimension().setMagnitude(100.0).setUnit("PT")))));
                } catch (Exception e) {
                    System.err.println("Chyba při vkládání obrázku: " + e.getMessage());
                }
            }

            // Apply for this row
            docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(insertRequests)).execute();
        }

        // 4. Compute total price
        double totalAmount = products.stream()
            .filter(p -> p != null)
            .mapToDouble(p -> {
                double price = p.getDiscountedPrice() != null ? p.getDiscountedPrice()
                                                              : (p.getPrice() != null ? p.getPrice() : 0.0);
                int qty = p.getBookedQuantity() > 0 ? p.getBookedQuantity()
                                                    : (p.getQuantityToBook() > 0 ? p.getQuantityToBook() : 1);
                return price * qty;
            })
            .sum();

        String totalText = "\n\nCena celkem: " + formatPriceDrop00(totalAmount) + " Kč";

        // 5. Find end index
        Document updatedDoc = docsService.documents().get(docId).execute();
        int endIndex = updatedDoc.getBody().getContent()
            .get(updatedDoc.getBody().getContent().size() - 1)
            .getEndIndex();

        int insertIndex = endIndex - 1;
        int textLength = totalText.length();
        int startOfInsertedText = insertIndex;
        int endOfInsertedText = insertIndex + textLength;

        // 6. Style requests
        List<Request> totalRequests = new ArrayList<>();
        totalRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                          .setText(totalText)
                                                          .setLocation(new Location().setIndex(insertIndex))));
        totalRequests.add(new Request().setUpdateParagraphStyle(new UpdateParagraphStyleRequest()
                                                                    .setFields("alignment")
                                                                    .setRange(new Range().setStartIndex(startOfInsertedText).setEndIndex(endOfInsertedText))
                                                                    .setParagraphStyle(new ParagraphStyle().setAlignment("END"))));
        totalRequests.add(new Request().setUpdateTextStyle(new UpdateTextStyleRequest()
                                                               .setFields("bold,fontSize")
                                                               .setRange(new Range().setStartIndex(startOfInsertedText).setEndIndex(endOfInsertedText))
                                                               .setTextStyle(new TextStyle()
                                                                                 .setBold(true)
                                                                                 .setFontSize(new Dimension().setMagnitude(16.0).setUnit("PT")))));

        docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(totalRequests)).execute();

        // 7. Share document
        Permission publicEditPermission = new Permission().setType("anyone").setRole("writer");
        driveService.permissions().create(docId, publicEditPermission)
            .setSendNotificationEmail(false)
            .execute();

        return "https://docs.google.com/document/d/" + docId + "/edit";
    }

    private static String buildCellText(Product product) {
        StringBuilder details = new StringBuilder();
        details.append("ID: ").append(nz(product.getCustomId())).append('\n')
            .append("Název: ").append(nz(product.getTitle())).append('\n')
            .append("Cena za kus: ").append(nz(formatPriceDrop00(product.getPrice()))).append(" Kč\n");

        if (product.getPlacement() == ProductPlacement.RENTAL) {
            details.append("Kauce: ").append(nz(formatPriceDrop00(product.getBail()))).append(" Kč\n")
                .append("ID umístění: ").append(nz(buildRentalPlacementId(product))).append('\n');
        }
        int effectiveQty = product.getBookedQuantity() > 0 ? product.getBookedQuantity() : product.getQuantityToBook();
        if (effectiveQty > 1) {
            details.append("Počet kusů: ").append(effectiveQty).append('\n')
                .append("Cena celkem: ").append(nz(formatPriceDrop00(effectiveQty * product.getPrice()))).append(" Kč\n");
        }
        return details.toString().strip();
    }

    private static String nz(Object o) { return o == null ? "-" : o.toString(); }

    public static String formatPriceDrop00(Double value) {
        if (value == null) return null;
        BigDecimal bd = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        if (bd.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
            return bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString();
        }
        return bd.toPlainString();
    }

    private GoogleCredentials loadCredentials() throws Exception {
        try (InputStream credentialsStream = openCredentialsStream()) {
            return ServiceAccountCredentials.fromStream(credentialsStream)
                .createScoped(List.of(
                    "https://www.googleapis.com/auth/documents",
                    "https://www.googleapis.com/auth/drive"
                ));
        }
    }

    /**
     * Opens the Google service-account JSON. Resolved lazily (only when a catalog is generated),
     * so a missing configuration does not prevent application startup. Never logs the content.
     */
    private static InputStream openCredentialsStream() throws IOException {
        String base64 = System.getenv(ENV_CREDENTIALS_BASE64);
        if (base64 != null && !base64.isBlank()) {
            try {
                return new ByteArrayInputStream(Base64.getMimeDecoder().decode(base64.strip()));
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException(ENV_CREDENTIALS_BASE64 + " is not valid Base64");
            }
        }
        String path = System.getenv(ENV_CREDENTIALS_FILE);
        if (path != null && !path.isBlank()) {
            Path file = Path.of(path.strip());
            if (!Files.isReadable(file)) {
                throw new IllegalStateException(ENV_CREDENTIALS_FILE + " points to a file that does not exist or is not readable");
            }
            return Files.newInputStream(file);
        }
        throw new IllegalStateException("Google service account credentials are not configured: set "
                                            + ENV_CREDENTIALS_BASE64 + " (Base64 JSON) or " + ENV_CREDENTIALS_FILE + " (file path)");
    }

    private static String buildRentalPlacementId(Product product) {
        return ProductMapper.buildRentalPlacementId(product.getRentalSection(), product.getRentalPlacement(), product.getCustomId());
    }
}