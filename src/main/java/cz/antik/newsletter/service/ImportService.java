package cz.antik.newsletter.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductImportDTO;
import cz.antik.newsletter.repository.CategoryRepository;
import org.modelmapper.ModelMapper;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class ImportService {

    private S3BucketStorageService s3BucketStorageService;

    private ProductService productService;

    RestTemplate restTemplate;

    CategoryRepository categoryRepository;

    private ModelMapper modelMapper;

    public ImportService(S3BucketStorageService s3BucketStorageService, ProductService productService, RestTemplate restTemplate, CategoryRepository categoryRepository, ModelMapper modelMapper) {
        this.s3BucketStorageService = s3BucketStorageService;
        this.productService = productService;
        this.restTemplate = restTemplate;
        this.categoryRepository = categoryRepository;
        this.modelMapper = modelMapper;
    }

    public List<Product> importProducts() throws JsonProcessingException {
//        https://www.antik-spomysl.cz/kt-get-products.php?page=6
        String fooResourceUrl
                = "https://www.antik-spomysl.cz/kt-get-products.php";
        HttpHeaders headers = new HttpHeaders();
        headers.add("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/54.0.2840.99 Safari/537.36");
        HttpEntity<String> entity = new HttpEntity<String>("parameters", headers);
        ResponseEntity<String> rateResponse =
                restTemplate.exchange(fooResourceUrl,
                        HttpMethod.GET, entity, new ParameterizedTypeReference<String>() {
                        });


        String response = rateResponse.getBody().replace("\"status\":\"\"", "\"status\":\"FOR_SALE\"")
                .replace("dateCreated", "dateCreatedFormat")
                .replace("lastUpdated", "lastUpdatedFormat")
                .replace("\\/", "/");
        ObjectMapper objectMapper = new ObjectMapper();
        TypeReference<List<ProductImportDTO>> listType = new TypeReference<List<ProductImportDTO>>() {};

        List<ProductImportDTO> products = objectMapper.readValue(response, listType);
        try {
            List<ProductImportDTO> products1 = objectMapper.readValue(response, listType);

        } catch (Exception e) {
            e.printStackTrace();
        }

        List<Product> realProducts = new ArrayList<>();

        products.stream()
                .limit(10)
                .forEach(productImportDTO -> {
            productImportDTO.setUsernameCreation("import");
            productImportDTO.setUsernameUpdate("import");


            String[] parts = productImportDTO.getDateCreatedFormat().split("\\.");

            Instant instant = LocalDateTime.parse(                   // Parse as an indeterminate `LocalDate`, devoid of time zone or offset-from-UTC. NOT a moment, NOT a point on the timeline.
                    "00:00 PM, "+ parts[1] + "/" + parts[0] +"/" + parts[2] ,        // This input uses a poor choice of format. Whenever possible, use standard ISO 8601 formats when exchanging date-time values as text. Conveniently, the java.time classes use the standard formats by default when parsing/generating strings.
                    DateTimeFormatter.ofPattern("hh:mm a, M/d/uuuu", Locale.GERMANY)  // Use single-character `M` & `d` when the number lacks a leading padded zero for single-digit values.
            )                                      // Returns a `LocalDateTime` object.
                    .atZone(                               // Apply a zone to that unzoned `LocalDateTime`, giving it meaning, determining a point on the timeline.
                            ZoneId.of("Europe/Berlin")       // Always specify a proper time zone with `Contintent/Region` format, never a 3-4 letter pseudo-zone such as `PST`, `CST`, or `IST`.
                    )                                      // Returns a `ZonedDateTime`. `toString` → 2018-05-12T16:30-04:00[America/Toronto].
                    .toInstant();

//            String stringDate = "00:00:00 AM, 22.12.2023";
//            String pattern = "hh:mm:ss a, EEE dd.MM.uuuu";
//            DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern(pattern, Locale.GERMANY);
//            LocalDateTime localDateTime = LocalDateTime.parse("00:00:00 AM, " + productImportDTO.getDateCreated(), dateTimeFormatter);
//            ZoneId zoneId = ZoneId.of("Germany/Berlin");
//            ZonedDateTime zonedDateTime = localDateTime.atZone(zoneId);
//            Instant instant = zonedDateTime.toInstant();
//            instant.f
            productImportDTO.setDateCreated(instant);
            productImportDTO.setLastUpdated(Instant.now());

//            categoryRepository.findAll().stream().map(category -> category.getTitle());

            productImportDTO.setCategories(productImportDTO.getCategories().stream().map(s ->  categoryRepository.findByTitleAndParentIdIsNull(s).getId()).collect(Collectors.toList()));
            productImportDTO.setSubcategories(productImportDTO.getSubcategories().stream().map(s ->  categoryRepository.findByTitleAndParentIdIsNotNull(s).getId()).collect(Collectors.toList()));

            productImportDTO.setProductImageUrl(s3BucketStorageService.downloadImage(productImportDTO.getProductImageUrl()));
            realProducts.add(convertEntityToDTO(productImportDTO));
        });

        productService.addNewProducts(realProducts);
        return null;
    }

    private Product convertEntityToDTO(ProductImportDTO productDAO) {
        Product dto = modelMapper.map(productDAO, Product.class);
        return dto;
    }
}

