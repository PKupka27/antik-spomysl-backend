package cz.antik.newsletter.controller;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.payload.request.DiscountProductsRequest;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.CustomerRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.ReservationRepository;
import cz.antik.newsletter.repository.SoldProductRepository;
import cz.antik.newsletter.repository.artregional.ARBackgroundRepository;
import cz.antik.newsletter.repository.artregional.ARCategoryRepository;
import cz.antik.newsletter.repository.artregional.ARMotiveRepository;
import cz.antik.newsletter.repository.artregional.ARProductRepository;
import cz.antik.newsletter.repository.artregional.legacy.ARImageInfoRepository;
import cz.antik.newsletter.service.OpenAiService;
import cz.antik.newsletter.service.S3BucketStorageService;
import cz.antik.newsletter.service.antik.ConfigurationService;
import cz.antik.newsletter.service.antik.CustomerService;
import cz.antik.newsletter.service.antik.ProductService;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/sample")
public class SampleDataController {

    @Autowired
    S3BucketStorageService service;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    ProductService productService;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    SoldProductRepository soldProductRepository;

    @Autowired
    ARImageInfoRepository arImageInfoRepository;

    @Autowired
    ARProductRepository arProductRepository;
    @Autowired
    ARMotiveRepository arMotiveRepository;
    @Autowired
    ARBackgroundRepository arBackgroundRepository;

    @Autowired
    ARCategoryRepository arCategoryRepository;

    @Autowired
    CustomerService customerService;

    @Autowired
    CustomerRepository customerRepository;

    @Autowired
    ConfigurationService configurationService;
    @Autowired
    OpenAiService openAiService;

    @Autowired
    private AmazonS3 amazonS3Client;

    @Value("${application.bucket.artregionalOriginal}")
    private String bucketName;

    private static final Pattern SECTION_RE   = Pattern.compile("^[A-Z]\\d{2}$");   // e.g. S38, S40
    private static final Pattern PLACEMENT_RE = Pattern.compile("^[A-Z0-9]{2}$");

    @GetMapping("/testt")
    public String test() {

        // 1) Load the products in the customId range
        List<ProductDAO> products =
            productRepository.findByCustomIdBetween("s21036", "s21097");

        // OPTIONAL: filter only discounted products
        var filtered = products.stream()
            .filter(p -> p.getStatus() == ProductStatus.DISCOUNTED)
            .collect(Collectors.toSet());

        System.out.println("Found " + filtered.size() + " products");

        Flux.fromIterable(filtered)

            // 2) For each product, call OpenAI
            .flatMap(product -> {

                String imageUrl = product.getProductImageUrl();

                return openAiService
                    .generateDescription(imageUrl, null, null, product.getPlacement())
                    .doOnSubscribe(s ->
                                       System.out.println("Calling OpenAI for product " + product.getCustomId())
                    )
                    .doOnError(e ->
                                   System.err.println("OpenAI ERROR for " + product.getCustomId() + ": " + e.getMessage())
                    )
                    // If OpenAI fails → skip this product, continue with others
                    .onErrorResume(e -> Mono.empty())
                    // If OK → wrap in Map.Entry
                    .map(ai -> Map.entry(product, ai));
            })

            // 3) Update and save product
            .flatMap(entry -> {

                ProductDAO p = entry.getKey();
                Map<String, String> ai = entry.getValue();

                System.out.println("Updating product " + p.getCustomId());

                p.setTitle(ai.get("title"));
                p.setDescription(ai.get("description"));
                productRepository.save(p);

                return Mono.fromCallable(() -> productRepository.save(p));
            })

            // 4) When everything is done
            .doOnComplete(() -> System.out.println("All updates finished."))
            .subscribe();

        // 5) Controller always returns early (async)
        return "OK - processing started";
    }



    @PostMapping()
    public String getKsProducts(@RequestBody List<Product> products) {
        var allProds = productRepository.findAll();


        Pattern pattern = Pattern.compile("\\(\\s*skladem\\s*(\\d+)\\s*ks\\s*\\)", Pattern.CASE_INSENSITIVE);

        var list2 = new ArrayList<Product>();
        for (Product product : products) {
            String title = product.getTitle();
            Matcher matcher = pattern.matcher(title);

            if (matcher.find()) {
            } else {
                list2.add(product);
            }
        }
//            } else {
//                product.setNumberOfPieces(1);
//

        // Print result

//        productRepository.saveAll(list);
//        productRepository.saveAll(filtered);
        return list2.stream().map(product -> product.getCustomId()).collect(Collectors.joining(","));
    }
    public static IdParts parseRentalIdFlexible(String id) {
        if (id == null) throw new IllegalArgumentException("id is null");

        // Normalize: uppercase, unify diacritics, collapse any non-alnum runs to single '-'
        String s = Normalizer.normalize(id, Normalizer.Form.NFKC)
            .toUpperCase(Locale.ROOT)
            .replace('\u00A0', ' ')
            .replaceAll("[^A-Z0-9]+", "-")
            .replaceAll("^-+|-+$", "");

        String[] parts = s.split("-");
        if (parts.length < 3) {
            throw new IllegalArgumentException("Invalid rental id format: " + id);
        }

        String rentalSection   = parts[0];                              // S38 / S40
        String rentalPlacement = parts[1];                              // ZA / 00
        String digitsOnly      = parts[2].replaceAll("\\D", "");        // numeric tail

        if (!SECTION_RE.matcher(rentalSection).matches()) {
            throw new IllegalArgumentException("Invalid section: " + rentalSection + " in " + id);
        }
        if (!PLACEMENT_RE.matcher(rentalPlacement).matches()) {
            throw new IllegalArgumentException("Invalid placement: " + rentalPlacement + " in " + id);
        }
        if (digitsOnly.isEmpty()) {
            throw new IllegalArgumentException("Missing numeric code in " + id);
        }

        // Ensure exactly 5 digits: left-pad; if longer, keep rightmost 5
        if (digitsOnly.length() > 5) {
            digitsOnly = digitsOnly.substring(digitsOnly.length() - 5);
        }
        String rentalCode = "f" + String.format("%05d", Integer.parseInt(digitsOnly));

        return new IdParts(rentalSection, rentalPlacement, rentalCode);
    }

    public record IdParts(String rentalSection, String rentalPlacement, String rentalCode) {}


//    @GetMapping("/import")
//    public List<Product> importData() throws JsonProcessingException {
//        List<String> allImages = productRepository.findAll().stream().flatMap(productDAO -> {
//            List<String> images = new ArrayList<>();
//            images.add(productDAO.getProductImageUrl());
//            if(productDAO.getOtherImagesUrl() != null) {
//                images.addAll(productDAO.getOtherImagesUrl());
//            }
//
//            return images.stream();
//        }).map(s -> s.replace("https://antik-pictures.s3.eu-north-1.amazonaws.com/", ""))
//                .collect(Collectors.toList());
//
//        String nextContinuationToken = null;
//        long totalObjects = 0;
//
//        do {
//            ListObjectsV2Request requestBuilder = new ListObjectsV2Request()
//                    .withBucketName(bucketName)
//                    .withContinuationToken(nextContinuationToken);
//
//            ListObjectsV2Result response = amazonS3Client.listObjectsV2(requestBuilder);
//
//            List<DeleteObjectRequest> unused =  response.getObjectSummaries().stream()
//                    .filter(s -> !s.getKey().contains("slide"))
//                    .filter(s -> !s.getKey().contains("logo"))
//                    .filter(s -> !s.getKey().contains("transparent"))
//                    .filter(s -> !s.getKey().contains("antik"))
//                    .filter(s -> !s.getKey().contains("prodejna"))
//                    .filter(s -> !s.getKey().contains("kolotoc"))
//                    .filter(s -> !allImages.contains(s.getKey()))
//                    .map(s3ObjectSummary -> new DeleteObjectRequest(s3ObjectSummary.getBucketName(), s3ObjectSummary.getKey()))
//
//                    .collect(Collectors.toList());
//
//            if(!unused.isEmpty()) {
//                nextContinuationToken = response.getNextContinuationToken();
//
//            }
//
//            unused.forEach(deleteObjectRequest -> {
//                amazonS3Client.deleteObject(deleteObjectRequest);
//            });
//
//            nextContinuationToken = response.getNextContinuationToken();
//        } while (nextContinuationToken != null);
//
//
//        return Collections.emptyList();
//    }


    public String uploadImageFromUrl(String imageUrl, String keyName) {
        try {
            // Step 1: Download the image from the URL
            URL url = new URL(imageUrl);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.connect();

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Failed to download image. HTTP Code: " + connection.getResponseCode());
            }

            try (InputStream inputStream = connection.getInputStream()) {
                // Step 2: Create ObjectMetadata
                ObjectMetadata metadata = new ObjectMetadata();
                metadata.setContentType("image/jpeg");
                metadata.setCacheControl("max-age=1864000");

                // Optionally set content length if known
                int contentLength = connection.getContentLength();
                if (contentLength > 0) {
                    metadata.setContentLength(contentLength);
                }

                // Step 3: Upload to S3
                amazonS3Client.putObject(bucketName, keyName, inputStream, metadata);

                System.out.println("Image uploaded successfully to S3 with key: " + keyName);
                return "https://artregional-original.s3.eu-north-1.amazonaws.com/" + keyName;
            }
        } catch (Exception e) {
            throw new RuntimeException("Error downloading or uploading image: " + e.getMessage(), e);
        }
    }

}