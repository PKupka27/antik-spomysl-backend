package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.Normalizer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.CurrencyRatesDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.ReservationDAO;
import cz.antik.newsletter.model.antik.ReservationStatus;
import cz.antik.newsletter.model.common.ERole;
import cz.antik.newsletter.model.common.Role;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.CustomerRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.ReservationRepository;
import cz.antik.newsletter.repository.RoleRepository;
import cz.antik.newsletter.repository.SoldProductRepository;
import cz.antik.newsletter.repository.UserRepository;
import cz.antik.newsletter.repository.artregional.ARBackgroundRepository;
import cz.antik.newsletter.repository.artregional.ARCategoryRepository;
import cz.antik.newsletter.repository.artregional.ARMotiveRepository;
import cz.antik.newsletter.repository.artregional.ARProductRepository;
import cz.antik.newsletter.repository.artregional.legacy.ARImageInfoRepository;
import cz.antik.newsletter.service.AuthService;
import cz.antik.newsletter.service.OpenAiService;
import cz.antik.newsletter.service.TranslationService;
import cz.antik.newsletter.service.antik.ConfigurationService;
import cz.antik.newsletter.service.antik.CustomerService;
import cz.antik.newsletter.service.antik.EmailService;
import cz.antik.newsletter.service.antik.ProductService;

import jakarta.mail.MessagingException;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/sample")
@RequiredArgsConstructor
public class SampleDataController {

    private final CurrencyRatesRepository currencyRatesRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;
    private final CategoryRepository categoryRepository;
    private final ReservationRepository reservationRepository;
    private final SoldProductRepository soldProductRepository;
    private final ARImageInfoRepository arImageInfoRepository;
    private final ARProductRepository arProductRepository;
    private final ARMotiveRepository arMotiveRepository;
    private final ARBackgroundRepository arBackgroundRepository;
    private final ARCategoryRepository arCategoryRepository;
    private final CustomerService customerService;
    private final CustomerRepository customerRepository;
    private final ConfigurationService configurationService;
    private final OpenAiService openAiService;
    private final TranslationService translationService;
    private final AuthService authService;
    private final RoleRepository roleRepository;
    private final EmailService emailService;
    private final UserRepository userRepository;

    @Value("${application.bucket.artregionalOriginal}")
    private String bucketName;

    private static final Pattern SECTION_RE   = Pattern.compile("^[A-Z]\\d{2}$");   // e.g. S38, S40
    private static final Pattern PLACEMENT_RE = Pattern.compile("^[A-Z0-9]{2}$");

    @GetMapping("/testt")
    public String test() throws MessagingException {
        return "";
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
//                .toList();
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
//                    .toList();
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

    @GetMapping("/init-test-data")
    public ResponseEntity<String> initBulkTestData() {
        reservationRepository.deleteAll();
        productRepository.deleteAll();

        List<ProductDAO> allProducts = new ArrayList<>();

        // 1. GENEROVÁNÍ PRODUKTŮ (20+ kusů)

        // --- VÍCEKUSÉ (TYP A) ---
        for (int i = 1; i <= 8; i++) {
            ProductDAO p = new ProductDAO();
            p.setId("multi-" + i);
            p.setCustomId("ZID-0" + i);
            p.setTitle("Thonet židle typ " + (10 + i));
            p.setNumberOfPieces(10 + i); // 11 až 18 kusů
            p.setBookedQuantity(0);
            p.setPrice(1200.0 + (i * 100));
            p.setStatus(ProductStatus.FOR_SALE);
            p.setPlacement(i % 2 == 0 ? ProductPlacement.OLD_STORE : ProductPlacement.NEW_STORE);
            allProducts.add(p);
        }

        // --- JEDNOKUSOVÉ - UNIKÁTY (TYP B) ---
        String[] uniques = {"Barokní zrcadlo", "Secesní váza", "Obraz Krajina", "Staré hodiny", "Perský koberec", "Stříbrný tác"};
        for (int i = 0; i < uniques.length; i++) {
            ProductDAO p = new ProductDAO();
            p.setId("unique-" + i);
            p.setCustomId("UNI-10" + i);
            p.setTitle(uniques[i]);
            p.setNumberOfPieces(1);
            p.setBookedQuantity(0);
            p.setPrice(5000.0 + (i * 1500));
            p.setStatus(ProductStatus.FOR_SALE);
            p.setPlacement(ProductPlacement.RENTAL);
            allProducts.add(p);
        }

        // --- DOPLŇKOVÉ ZBOŽÍ (TYP C) ---
        for (int i = 1; i <= 6; i++) {
            ProductDAO p = new ProductDAO();
            p.setId("misc-" + i);
            p.setCustomId("MISC-90" + i);
            p.setTitle("Dekorační set " + i);
            p.setNumberOfPieces(5);
            p.setBookedQuantity(0);
            p.setPrice(450.0);
            p.setStatus(ProductStatus.FOR_SALE);
            p.setPlacement(ProductPlacement.OLD_STORE);
            allProducts.add(p);
        }

        productRepository.saveAll(allProducts);

        // 2. VYTVOŘENÍ REZERVACÍ PRO TESTOVÁNÍ STAVŮ

        // Rezervace 1: NEW (Zákazník Novák - chce 5 židlí)
        ReservationDAO res1 = createBaseRes("res-1", "Karel", "Novák", "novak@email.cz", ReservationStatus.NEW);
        ProductDAO item1 = cloneProduct(allProducts.get(0)); // První Thonetka
        item1.setQuantityToBook(5);
        res1.setProducts(List.of(item1));

        // Rezervace 2: CONFIRMED (Zákazník Svoboda - má zarezervovány 2 unikáty)
        ReservationDAO res2 = createBaseRes("res-2", "Petr", "Svoboda", "svoboda@seznam.cz", ReservationStatus.CONFIRMED);
        ProductDAO item2 = cloneProduct(allProducts.get(8)); // Zrcadlo
        ProductDAO item3 = cloneProduct(allProducts.get(9)); // Váza
        item2.setBookedQuantity(1);
        item3.setBookedQuantity(1);
        res2.setProducts(List.of(item2, item3));

        // Aktualizace stavu produktů v DB pro tu potvrzenou rezervaci
        allProducts.get(8).setNumberOfPieces(0);
        allProducts.get(8).setBookedQuantity(1);
        allProducts.get(9).setNumberOfPieces(0);
        allProducts.get(9).setBookedQuantity(1);

        // Rezervace 3: WAITING_FOR_PAYMENT (Zákazník Černý - 10 dekoračních setů)
        ReservationDAO res3 = createBaseRes("res-3", "Jan", "Černý", "cerny@test.com", ReservationStatus.WAITING_FOR_PAYMENT);
        ProductDAO item4 = cloneProduct(allProducts.get(15));
        item4.setBookedQuantity(10);
        res3.setProducts(List.of(item4));

        productRepository.saveAll(allProducts);
        reservationRepository.saveAll(List.of(res1, res2, res3));

        return ResponseEntity.ok("20+ produktů a 3 testovací rezervace vytvořeny.");
    }

    // Pomocné metody
    private ReservationDAO createBaseRes(String id, String name, String surname, String email, ReservationStatus status) {
        ReservationDAO res = new ReservationDAO();
        res.setId(id);
        res.setName(name);
        res.setSurname(surname);
        res.setEmail(email);
        res.setStatus(status);
        res.setDateCreated(Instant.now());
        return res;
    }

    private ProductDAO cloneProduct(ProductDAO original) {
        ProductDAO copy = new ProductDAO();
        copy.setId(original.getId());
        copy.setCustomId(original.getCustomId());
        copy.setTitle(original.getTitle());
        copy.setNumberOfPieces(original.getNumberOfPieces());
        copy.setPrice(original.getPrice());
        copy.setPlacement(original.getPlacement());
        copy.setStatus(original.getStatus());
        return copy;
    }

    @GetMapping("/init-test-data-bulk")
    public ResponseEntity<String> initBulkTest() {

        List<ProductDAO> allProducts = new ArrayList<>();

        // 1. VOLNÉ JEDNOKUSOVÉ PRODUKTY (Unikáty, které uvidíš v shopu)
        String[] uniqueTitles = {
            "Barokní zrcadlo se zlatým rámem", "Secesní váza (Loetz)", "Obraz - Zimní krajina",
            "Starožitné krbové hodiny", "Perský koberec Tabriz", "Stříbrný tác po babičce",
            "Bronzová soška jelena", "Lidová truhla malovaná", "Starý psací stroj Underwood"
        };

        for (int i = 0; i < uniqueTitles.length; i++) {
            ProductDAO p = new ProductDAO();
            p.setId("unique-free-" + i);
            p.setCustomId("UNI-FREE-" + (100 + i));
            p.setTitle(uniqueTitles[i]);
            p.setNumberOfPieces(1); // JEDNOKUSOVKA
            p.setBookedQuantity(0);
            p.setPrice(3000.0 + (i * 1200));
            p.setStatus(ProductStatus.FOR_SALE);
            p.setPlacement(i % 3 == 0 ? ProductPlacement.RENTAL : ProductPlacement.NEW_STORE);
            allProducts.add(p);
        }

        // 2. VOLNÉ VÍCEKUSÉ PRODUKTY (Sady židlí, dekorace)
        for (int i = 1; i <= 6; i++) {
            ProductDAO p = new ProductDAO();
            p.setId("multi-free-" + i);
            p.setCustomId("SET-00" + i);
            p.setTitle("Sada sklenic " + i + " (6ks)");
            p.setNumberOfPieces(12); // Hodně kusů
            p.setBookedQuantity(0);
            p.setPrice(800.0 + (i * 100));
            p.setStatus(ProductStatus.FOR_SALE);
            p.setPlacement(ProductPlacement.OLD_STORE);
            allProducts.add(p);
        }

        // 3. PRODUKTY JIŽ ZAREZERVOVANÉ (Aby byl vidět pohyb v adminu)

        // Židle pro rezervaci (vícekusá)
        ProductDAO multiInRes = new ProductDAO();
        multiInRes.setId("multi-res-1");
        multiInRes.setCustomId("ZID-RES");
        multiInRes.setTitle("Thonet židle (rezervační sada)");
        multiInRes.setNumberOfPieces(5);    // 5 je ještě volných
        multiInRes.setBookedQuantity(3);  // 3 už jsou "v balíčku"
        multiInRes.setStatus(ProductStatus.FOR_SALE);
        multiInRes.setPrice(1500.0);
        multiInRes.setPlacement(ProductPlacement.OLD_STORE);
        allProducts.add(multiInRes);

        // Unikát pro rezervaci (už není skladem, uvidíš ho jen v adminu)
        ProductDAO uniqueInRes = new ProductDAO();
        uniqueInRes.setId("unique-res-1");
        uniqueInRes.setCustomId("UNI-RES");
        uniqueInRes.setTitle("Starožitný prsten (Rezervováno)");
        uniqueInRes.setNumberOfPieces(0);   // Nula skladem
        uniqueInRes.setBookedQuantity(1); // 1 v rezervaci
        uniqueInRes.setStatus(ProductStatus.BOOKED); // Status změněn
        uniqueInRes.setPrice(8500.0);
        uniqueInRes.setPlacement(ProductPlacement.NEW_STORE);
        allProducts.add(uniqueInRes);

        productRepository.saveAll(allProducts);

        // 4. VYTVOŘENÍ TESTOVACÍCH REZERVACÍ

        // Rezervace A: CONFIRMED (Ta židle a prsten)
        ReservationDAO res1 = new ReservationDAO();
        res1.setId("res-confirmed-bulk");
        res1.setSurname("Potvrzený");
        res1.setEmail("potvrzeny@test.cz");
        res1.setStatus(ReservationStatus.CONFIRMED);
        res1.setDateCreated(Instant.now());

        // Do listu produktů v rezervaci dáváme ty, co mají bookedQuantity > 0
        res1.setProducts(List.of(cloneProduct(multiInRes), cloneProduct(uniqueInRes)));

        // Rezervace B: NEW (Zákazník chce 1 ks z volného zrcadla)
        ReservationDAO res2 = new ReservationDAO();
        res2.setId("res-new-bulk");
        res2.setSurname("Zájemce");
        res2.setEmail("zajemce@test.cz");
        res2.setStatus(ReservationStatus.NEW);

        ProductDAO itemFromFree = cloneProduct(allProducts.get(0)); // Vezmeme to zrcadlo
        itemFromFree.setQuantityToBook(1); // Jen požadavek
        res2.setProducts(List.of(itemFromFree));

        reservationRepository.saveAll(List.of(res1, res2));

        return ResponseEntity.ok("Vytvořeno: 9 unikátů, 6 vícekusých sad a 2 aktivní rezervace.");
    }

    @GetMapping("default-user")
    public void defaultUser() {
        userRepository.deleteAll();
        roleRepository.deleteAll();
        Role role = new Role();
        role.setName(ERole.ROLE_ADMIN);
        Role role1 = new Role();
        role1.setName(ERole.ROLE_ARTREGIONAL);
        roleRepository.saveAll(List.of(role1, role));
        SignupRequest signupRequest = new SignupRequest();
        signupRequest.setEmail("pkupka27@gmail.com");
        signupRequest.setUsername("kupka");
        signupRequest.setPassword("kupkakupka");
        signupRequest.setRoles(Set.of("admin", "artregional"));
        this.authService.registerUser(signupRequest);
    }

    @GetMapping("translate-categories")
    public ResponseEntity<String> translateCategories() {
        int count = translationService.translatePendingCategories();
        return ResponseEntity.ok("Přeloženo kategorií: " + count);
    }

}