package cz.antik.newsletter.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.ByteArrayContent;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.google.api.services.docs.v1.Docs;
import com.google.api.services.docs.v1.model.*;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.Permission;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import org.apache.commons.io.IOUtils;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.Product;

import static java.lang.StringTemplate.STR;


@Service
public class GoogleDocsService {

    private static final String APPLICATION_NAME = "Product Catalog Generator";
    private static final String CREDENTIALS_FILE_PATH = "/credentials.json";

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

        // 1. Vytvoř nový dokument
        Document doc = docsService.documents().create(new Document().setTitle(title)).execute();
        String docId = doc.getDocumentId();

        // 2. Vlož tabulku
        List<Request> requests = new ArrayList<>();
        requests.add(new Request().setInsertTable(new InsertTableRequest()
                                                      .setRows(products.size())
                                                      .setColumns(2)
                                                      .setLocation(new Location().setIndex(1))));
        docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(requests)).execute();

        // 3. Pro každý produkt zvlášť: získej aktuální indexy a vlož obsah
        for (int i = 0; i < products.size(); i++) {
            Product product = products.get(i);

            // Znovu načti dokument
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
            TableCell leftCell = row.getTableCells().get(0);   // Obrázek
            TableCell rightCell = row.getTableCells().get(1);  // Text

            int leftCellIndex = leftCell.getStartIndex();
            int rightCellIndex = rightCell.getStartIndex();

            List<Request> insertRequests = new ArrayList<>();

            // Text v pravé buňce
            String cellText = buildCellText(product);
            insertRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                               .setText(cellText)
                                                               .setLocation(new Location().setIndex(rightCellIndex + 1))));

            // Obrázek v levé buňce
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

                    Permission permission = new Permission()
                        .setType("anyone")
                        .setRole("writer");
                    driveService.permissions().create(uploadedImage.getId(), permission).execute();

                    String imageUrl = "https://drive.google.com/uc?id=" + uploadedImage.getId();

                    insertRequests.add(new Request().setInsertInlineImage(new InsertInlineImageRequest()
                                                                              .setUri(imageUrl)
                                                                              .setLocation(new Location().setIndex(leftCellIndex + 1))
                                                                              .setObjectSize(new Size()
                                                                                                 .setHeight(new Dimension().setMagnitude(100.0).setUnit("PT"))
                                                                                                 .setWidth(
                                                                                                     new Dimension().setMagnitude(100.0).setUnit("PT")))));
                } catch (Exception e) {
                    System.err.println("Chyba při vkládání obrázku: " + e.getMessage());
                }
            }

            // BatchUpdate pro tento jeden produkt
            docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(insertRequests)).execute();
        }

        // 4. Compute total price
        double totalAmount = products.stream()
            .filter(p -> p != null)
            .mapToDouble(p -> {
                double price = p.getDiscountedPrice() != null ? p.getDiscountedPrice() :
                               (p.getPrice() != null ? p.getPrice() : 0.0);
                int qty = (p.getQuantityToBook() != null && p.getQuantityToBook() > 0)
                          ? p.getQuantityToBook()
                          : 1;
                return price * qty;
            })
            .sum();

        String totalText = "\n\nCena celkem: " + formatPriceDrop00(totalAmount) + " Kč";

// ✅ 5. Get document to find end index
        Document updatedDoc = docsService.documents().get(docId).execute();
        int endIndex = updatedDoc.getBody().getContent()
            .get(updatedDoc.getBody().getContent().size() - 1)
            .getEndIndex();

// Calculate where we will insert the text
        int insertIndex = endIndex - 1;
        int textLength = totalText.length();
        int startOfInsertedText = insertIndex;
        int endOfInsertedText = insertIndex + textLength;

// ✅ 6. Build requests
        List<Request> totalRequests = new ArrayList<>();

// Insert text
        totalRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                          .setText(totalText)
                                                          .setLocation(new Location().setIndex(insertIndex))));

// Align paragraph to the right (END)
        totalRequests.add(new Request().setUpdateParagraphStyle(new UpdateParagraphStyleRequest()
                                                                    .setFields("alignment")
                                                                    .setRange(new Range()
                                                                                  .setStartIndex(startOfInsertedText)
                                                                                  .setEndIndex(endOfInsertedText))
                                                                    .setParagraphStyle(new ParagraphStyle().setAlignment("END"))));

// Make text bold + bigger
        totalRequests.add(new Request().setUpdateTextStyle(new UpdateTextStyleRequest()
                                                               .setFields("bold,fontSize")
                                                               .setRange(new Range()
                                                                             .setStartIndex(startOfInsertedText)
                                                                             .setEndIndex(endOfInsertedText))
                                                               .setTextStyle(new TextStyle()
                                                                                 .setBold(true)
                                                                                 .setFontSize(new Dimension().setMagnitude(16.0).setUnit("PT")))));

// Execute
        docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(totalRequests)).execute();


        // 4. Sdílej dokument s Google účtem
        Permission publicEditPermission = new Permission()
            .setType("anyone")
            .setRole("writer");

        driveService.permissions().create(docId, publicEditPermission)
            .setSendNotificationEmail(false)
            .execute();

        return "https://docs.google.com/document/d/" + docId + "/edit";
    }

    private static String buildCellText(Product product) {
        String details = STR."""
        ID: \{nz(product.getCustomId())}
        Název: \{nz(product.getTitle())}
        Cena za kus: \{nz(formatPriceDrop00(product.getPrice()))} Kč
        """;

        if (product.getPlacement() == ProductPlacement.RENTAL) {
            details += STR."""
            Kauce: \{nz(formatPriceDrop00(product.getBail()))} Kč
            ID umístění: \{nz(product.getRentalPlacementId())} Kč
            """;
        }
        if (product.getNumberOfPieces() != null && product.getNumberOfPieces() > 1 && product.getQuantityToBook() != null) {
            details += STR."""
            Počet kusů: \{nz(product.getQuantityToBook())}
            Cena celkem: \{nz(formatPriceDrop00(product.getQuantityToBook() * product.getPrice()))} Kč
            """;
        }
        return details.strip();
    }

    private static String nz(Object o) { return o == null ? "-" : o.toString(); }

    public static String formatPriceDrop00(Double value) {
        if (value == null) return null;
        BigDecimal bd = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        // if it's an integer amount after rounding, print without decimals
        if (bd.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
            return bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString();
        }
        // otherwise keep 2 decimals
        return bd.toPlainString();
    }

    private GoogleCredentials loadCredentials() throws Exception {
        InputStream credentialsStream = getClass().getResourceAsStream(CREDENTIALS_FILE_PATH);
        return ServiceAccountCredentials.fromStream(credentialsStream)
            .createScoped(List.of(
                "https://www.googleapis.com/auth/documents",
                "https://www.googleapis.com/auth/drive"
            ));
    }
}