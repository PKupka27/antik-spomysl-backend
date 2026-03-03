//package cz.antik.newsletter.wp;
//
//import com.amazonaws.services.s3.AmazonS3;
//
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.http.MediaType;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.RequestBody;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RestController;
//
//import java.text.Normalizer;
//import java.time.Instant;
//import java.util.List;
//import java.util.Optional;
//import java.util.regex.Matcher;
//import java.util.regex.Pattern;
//import java.util.stream.Collectors;
//
//import cz.antik.newsletter.model.ProductPlacement;
//import cz.antik.newsletter.model.antik.ProductDAO;
//import cz.antik.newsletter.model.antik.ProductStatus;
//import cz.antik.newsletter.model.common.Dimension;
//import cz.antik.newsletter.repository.ProductRepository;
//
//import jakarta.validation.Valid;
//import lombok.RequiredArgsConstructor;
//
//@RestController
//@RequestMapping("/api")
//@RequiredArgsConstructor
//public class ScrapeController {
//
//    private final ScrapeService scrapeService;
//    private final ProductRepository productRepository;
//    private final UploadController uploadController;
//    @Autowired
//    private AmazonS3 amazonS3Client;
//
//    private final String bucketName = "antik-pictures2";
//
//    /** A) Get ONLY the product detail links ("Zobrazit") from the admin list. */
//    @PostMapping(path = "/admin/links", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public LinksResponse getAdminLinks(@Valid @RequestBody AdminListRequest req) throws Exception {
//        String listUrl = req.baseUrl().replaceAll("/+$","") + "/wp-admin/edit.php?post_type=" + req.postType();
//        WpAuthSession session = new WpAuthSession(req.baseUrl());
//        session.login(req.username(), req.password());
//        AdminProductLister lister = new AdminProductLister(listUrl);
//        List<String> links = lister.getAllProductViewLinks(session, req.maxPages());
//        return new LinksResponse(links);
//    }
//
//    /** B) Scrape protected detail pages for given URLs. */
//    @PostMapping(path = "/admin/scrape", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public List<ProductDetail> scrapeAdminProtected(@Valid @RequestBody AdminScrapeRequest req) throws Exception {
//        WpAuthSession session = new WpAuthSession(req.baseUrl());
//        session.login(req.username(), req.password());
//        return scrapeService.scrapeProtected(req.urls(), session);
//    }
//
//    /** C) Full run: login -> list links -> scrape them, return both links + details. */
////    @PostMapping(path = "/admin/full-run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public FullRunResponse fullRunv1(@Valid @RequestBody FullRunRequest req) throws Exception {
//        var listToDelete = productRepository.findByPlacementAndUsernameUpdateIgnoreCase(ProductPlacement.RENTAL, "import");
//        productRepository.deleteAll(listToDelete);
//
//        String listUrl = req.baseUrl().replaceAll("/+$","") + "/wp-admin/edit.php?post_type=" + req.postType();
//        WpAuthSession session = new WpAuthSession(req.baseUrl());
//        session.login(req.username(), req.password());
//
//        AdminProductLister lister = new AdminProductLister(listUrl);
//        List<String> links = lister.getAllProductViewLinks(session, req.maxPages());
//
//        List<ProductDetail> details = scrapeService.scrapeProtected(links, session);
////
//        var listToSave = details.stream()
//            .map(productDetail -> {
//            var prod = new ProductDAO();
//            prod.setPlacement(ProductPlacement.RENTAL);
//            prod.setStatus(ProductStatus.DRAFT);
//            prod.setCustomId(productDetail.id());
//            prod.setUsernameUpdate("import");
//            prod.setUsernameCreation("import");
//            prod.setBail(parseKauceToDouble(productDetail.kauce()));
//            prod.setTitle(productDetail.title());
//            prod.setDescription(productDetail.popis());
//            prod.setDimension(parseDimensions(productDetail.rozmery()));
//            prod.setOtherImagesUrl(productDetail.otherImages());
//            prod.setProductImageUrl(productDetail.mainImage());
//            prod.setNumberOfPieces(getPieces(productDetail.pocetKusu()));
//            return prod;
//        }).map(productDAO -> {
//                List<String> otherImgs = productDAO.getOtherImagesUrl().stream().map(s -> {
//                    String s3Url = uploadController.uploadWpImageToS3(
//                        //productDetail.mainImage(),
//                        s,
//                        productDAO.getCustomId() + String.valueOf(Instant.now().toEpochMilli()),
//                        // let it auto-generate key from content hash
//                        bucketName,               // your bucket
//                        session,                              // your logged-in WpAuthSession
//                        amazonS3Client                        // your already-configured client
//                    );
//                    return s3Url;
//                }).toList();
//
//                productDAO.setOtherImagesUrl(otherImgs);
//                return productDAO;
//            })
//            .map(productDAO -> {
//                String s3Url = uploadController.uploadWpImageToS3(
//                    //productDetail.mainImage(),
//                    productDAO.getProductImageUrl(),
//                    "thumb" + productDAO.getCustomId() + String.valueOf(Instant.now().toEpochMilli()),
//                    // let it auto-generate key from content hash
//                    bucketName,               // your bucket
//                    session,                              // your logged-in WpAuthSession
//                    amazonS3Client                        // your already-configured client
//                );
//                productDAO.setProductImageUrl(s3Url);
//                return productDAO;
//            })
//            .collect(Collectors.toList());
//        productRepository.saveAll(listToSave);
//        return new FullRunResponse(null, null);
//    }
//
//    /** C) Full run: login -> list links -> scrape them, return both links + details. */
//    @PostMapping(path = "/admin/full-run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public FullRunResponse fullRun(@Valid @RequestBody FullRunRequest req) throws Exception {
//
//        String listUrl = req.baseUrl().replaceAll("/+$","") + "/wp-admin/edit.php?post_type=" + req.postType();
//        WpAuthSession session = new WpAuthSession(req.baseUrl());
//        session.login(req.username(), req.password());
//
//        AdminProductLister lister = new AdminProductLister(listUrl);
//        List<String> links = lister.getAllProductViewLinks(session, req.maxPages());
//
//        List<ProductDetail> details = scrapeService.scrapeProtected(links, session);
////
//        var listToSave = details.stream()
//            .map(productDetail -> {
//                var prod = productRepository.findByCustomIdAndTitle(productDetail.id(), productDetail.title());
//                Dimension di = prod.getDimension();
//                di.setWidth(getWidth(productDetail.rozmery()));
//                prod.setDimension(di);
//                return prod;
//            })
//            .collect(Collectors.toList());
//        productRepository.saveAll(listToSave);
//        return new FullRunResponse(null, null);
//    }
//
//    private Long getWidth(String rozmery) {
//        if (rozmery == null) return null;
//
//        // normalize diacritics & spaces
//        String s = Normalizer.normalize(rozmery, Normalizer.Form.NFKC)
//            .replace('\u00A0', ' ')
//            .trim();
//
//        // match Š / š (and optionally plain S if you want): [ŠS]
//        Matcher m = Pattern.compile("(?iu)Š\\s*([0-9]+)").matcher(s);
//        if (m.find()) {
//            try { return Long.parseLong(m.group(1)); }
//            catch (NumberFormatException ignored) { /* fall through */ }
//        }
//        return null;
//    }
//
//    private Integer getPieces(String pocetKuse) {
//        Integer pcs = Optional.ofNullable(pocetKuse)
//            .map(v -> v.replaceAll("\\D+",""))
//            .filter(s -> !s.isBlank())
//            .map(Integer::valueOf)
//            .orElse(null);
//
//        return pcs;
//    }
//
////////////////////////////////////////////////////////////////
//// drop this inside your ScrapeService (or a util class)
////////////////////////////////////////////////////////////////
//    /** Parse "rozmery" like: "V19 x Š7 x H4 cm" → Dimension(height=19, width=7, depth=4). */
//    private static Dimension parseDimensions(String rozmery) {
//        if (rozmery == null) return new Dimension(null, null, null);
//
//        // 1) Normalize & clean
//        String s = Normalizer.normalize(rozmery, Normalizer.Form.NFKC)  // fix diacritics & width
//            .replace('\u00A0', ' ')                                  // nbsp -> space
//            .replace('×', 'x')
//            .replaceAll("\\s+", " ")
//            .trim();
//
//        // 2) Try full-word labels first (Czech)
//        Long h = extractNumber(s, Pattern.compile("(?iu)\\b(výška|vyska)\\s*:?\\s*([0-9]+(?:[.,][0-9]+)?)"));
//        Long w = extractNumber(s, Pattern.compile("(?iu)\\b(šířka|sirka)\\s*:?\\s*([0-9]+(?:[.,][0-9]+)?)"));
//        Long d = extractNumber(s, Pattern.compile("(?iu)\\b(hloubka)\\s*:?\\s*([0-9]+(?:[.,][0-9]+)?)"));
//
//        // 3) Fallback to single-letter markers: V(ýška)=height, Š(ířka)/S=width, H(loubka)=depth
//        if (h == null || w == null || d == null) {
//            Matcher m = Pattern.compile("(?iu)\\b([všsh])\\s*:?\\s*([0-9]+(?:[.,][0-9]+)?)").matcher(s);
//            while (m.find()) {
//                String label = m.group(1).toLowerCase();      // v / š / s / h
//                Long val = toLong(m.group(2));
//                if (val == null) continue;
//                switch (label) {
//                    case "v" -> { if (h == null) h = val; }
//                    case "š", "s" -> { if (w == null) w = val; }   // accept plain 's' too
//                    case "h" -> { if (d == null) d = val; }
//                }
//            }
//        }
//
//        return new Dimension(h, w, d);
//    }
//
//    private static Long extractNumber(String text, Pattern p) {
//        Matcher m = p.matcher(text);
//        if (m.find()) return toLong(m.group(2));
//        return null;
//    }
//
//    private static Long toLong(String num) {
//        if (num == null) return null;
//        try {
//            double d = Double.parseDouble(num.replace(',', '.'));
//            return Math.round(d); // centimeters → whole number
//        } catch (NumberFormatException e) {
//            return null;
//        }
//    }
//
//    /** Helper: get first captured number and round to Long (handles comma/decimal). */
//    private static Long extractFirstNumber(String text, Pattern pattern) {
//        Matcher m = pattern.matcher(text);
//        if (m.find()) {
//            String num = m.group(1).replace(',', '.');
//            try {
//                double d = Double.parseDouble(num);
//                return Math.round(d); // centimeters → whole number
//            } catch (NumberFormatException ignored) {
//                // fall through
//            }
//        }
//        return null;
//    }
//
//    // inside your ScrapeService (or a util class)
//    private static Double parseKauceToDouble(String kauceRaw) {
//        if (kauceRaw == null) return null;
//
//        // normalize: remove NBSP, trim
//        String s = kauceRaw.replace('\u00A0', ' ').trim();
//
//        // keep only digits, separators (comma/dot), minus; drop currency text and spaces
//        s = s.replaceAll("[^0-9,.-]", "");
//
//        if (s.isEmpty()) return null;
//
//        // if both ',' and '.' are present -> assume the LAST separator is the decimal sep
//        boolean hasComma = s.indexOf(',') >= 0;
//        boolean hasDot   = s.indexOf('.') >= 0;
//
//        if (hasComma && hasDot) {
//            int lastComma = s.lastIndexOf(',');
//            int lastDot   = s.lastIndexOf('.');
//            char decimalSep = (lastComma > lastDot) ? ',' : '.';
//            char groupSep   = (decimalSep == ',') ? '.' : ',';
//
//            // remove grouping sep entirely
//            s = s.replace(String.valueOf(groupSep), "");
//            // convert decimal sep to '.'
//            s = s.replace(decimalSep, '.');
//        } else if (hasComma ^ hasDot) {
//            // only one kind of separator present
//            char sep = hasComma ? ',' : '.';
//            int last = s.lastIndexOf(sep);
//            int digitsAfter = countTrailingDigits(s, last + 1);
//
//            if (digitsAfter == 0) {
//                // trailing separator => treat as thousands separator; drop all seps
//                s = s.replace(",", "").replace(".", "");
//            } else if (digitsAfter >= 3) {
//                // likely thousands separator (e.g., 1.234 or 1,234,567) -> drop all seps
//                s = s.replace(",", "").replace(".", "");
//            } else {
//                // likely decimal (1 or 2 digits) -> normalize to dot
//                if (sep == ',') s = s.replace(',', '.'); // keep as decimal
//                // if sep is dot, it's already decimal
//                // also remove any other occurrences of the same sep that are thousands (rare)
//                int first = s.indexOf(sep);
//                if (first != last) {
//                    // keep the last (decimal), remove earlier ones
//                    String before = s.substring(0, last).replace(String.valueOf(sep), "");
//                    String after  = s.substring(last + 1);
//                    s = before + "." + after;
//                }
//            }
//        } else {
//            // only digits (e.g., "45000") -> nothing to do
//        }
//
//        // final cleanup: strip stray '+' or multiple minus
//        s = s.replaceAll("(?<!^)-", ""); // keep leading '-' only
//
//        try {
//            return Double.parseDouble(s);
//        } catch (NumberFormatException e) {
//            return null;
//        }
//    }
//
//    private static int countTrailingDigits(String s, int from) {
//        int n = 0;
//        for (int i = from; i < s.length(); i++) {
//            char c = s.charAt(i);
//            if (c >= '0' && c <= '9') n++;
//            else break;
//        }
//        return n;
//    }
//
//
//}