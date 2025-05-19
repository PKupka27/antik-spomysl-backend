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
import java.net.URL;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import cz.antik.newsletter.model.Product;

@Service
public class GoogleDocsService {

    private static final String APPLICATION_NAME = "Product Catalog Generator";
    private static final String CREDENTIALS_FILE_PATH = "/credentials.json";
    private static final String SHARE_WITH_EMAIL = "nabytekspomysl@gmail.com"; // <-- nahraď za svůj účet

    public String createProductCatalog(List<Product> products) throws Exception {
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
        Document doc = docsService.documents().create(new Document().setTitle("Product Catalog3")).execute();
        String docId = doc.getDocumentId();

        // 2. Vlož tabulku
        List<Request> requests = new ArrayList<>();
        requests.add(new Request().setInsertTable(new InsertTableRequest()
                                                      .setRows(products.size())
                                                      .setColumns(2)
                                                      .setLocation(new Location().setIndex(1))));
        docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(requests)).execute();

        // 3. Získej aktualizovaný dokument (pro indexy buněk)
        Document updatedDoc = docsService.documents().get(docId).execute();
        List<StructuralElement> content = updatedDoc.getBody().getContent();

        List<Request> insertRequests = new ArrayList<>();
        int productIndex = 0;

        for (StructuralElement element : content) {
            if (element.getTable() != null) {
                Table table = element.getTable();
                for (TableRow row : table.getTableRows()) {
                    if (productIndex >= products.size()) break;

                    Product product = products.get(productIndex);
                    TableCell leftCell = row.getTableCells().get(0);
                    TableCell rightCell = row.getTableCells().get(1);

                    int leftCellIndex = leftCell.getStartIndex();
                    int rightCellIndex = rightCell.getStartIndex();

                    String cellText = "ID: " + product.getId() + "\n"
                                      + "Title: " + product.getTitle() + "\n"
                                      + "Price: " + product.getPrice() + " Kč";

                    // Levá buňka
                    insertRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                                       .setText("\n")
                                                                       .setLocation(new Location().setIndex(leftCellIndex + 1))));
                    insertRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                                       .setText(cellText)
                                                                       .setLocation(new Location().setIndex(leftCellIndex + 2))));

                    // Pravá buňka – vytvoř odstavec
                    insertRequests.add(new Request().setInsertText(new InsertTextRequest()
                                                                       .setText("\n")
                                                                       .setLocation(new Location().setIndex(rightCellIndex + 2))));

                    // Vložit obrázek
                    if (product.getProductImageUrl() != null && !product.getProductImageUrl().isBlank()) {
                        try (InputStream imageStream = new URL(product.getProductImageUrl()).openStream()) {
                            byte[] imageBytes = IOUtils.toByteArray(imageStream);

                            // 1. Nahraj na Drive
                            File imageFile = new File();
                            imageFile.setName("product-img-" + product.getId());
                            imageFile.setMimeType("image/jpeg");

                            ByteArrayContent mediaContent = new ByteArrayContent("image/jpeg", imageBytes);
                            File uploadedImage = driveService.files().create(imageFile, mediaContent)
                                .setFields("id")
                                .execute();

                            // 2. Sdílej jako veřejné
                            Permission permission = new Permission()
                                .setType("anyone")
                                .setRole("reader");
                            driveService.permissions().create(uploadedImage.getId(), permission).execute();

                            // 3. Vlož obrázek do dokumentu
                            String imageUrl = "https://drive.google.com/uc?id=" + uploadedImage.getId();
                            insertRequests.add(new Request().setInsertInlineImage(new InsertInlineImageRequest()
                                                                                      .setUri(imageUrl)
                                                                                      .setLocation(new Location().setIndex(rightCellIndex + 2))
                                                                                      .setObjectSize(new Size().setHeight(new Dimension().setMagnitude(100.0).setUnit("PT"))
                                                                                                         .setWidth(new Dimension().setMagnitude(100.0).setUnit("PT")))));
                        } catch (Exception e) {
                            System.err.println("Chyba při vkládání obrázku: " + e.getMessage());
                        }
                    }

                    productIndex++;
                }
                break;
            }
        }

        // 4. Vlož všechny texty a obrázky
        docsService.documents().batchUpdate(docId, new BatchUpdateDocumentRequest().setRequests(insertRequests)).execute();

        // 5. Sdílej dokument s tvým Google účtem
        Permission userPermission = new Permission()
            .setType("user")
            .setRole("writer")
            .setEmailAddress(SHARE_WITH_EMAIL);

        driveService.permissions().create(docId, userPermission)
            .setSendNotificationEmail(false)
            .execute();

        return "https://docs.google.com/document/d/" + docId + "/edit";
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