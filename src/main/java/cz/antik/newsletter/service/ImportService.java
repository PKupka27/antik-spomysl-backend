package cz.antik.newsletter.service;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductImportDTO;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;

import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class ImportService {

    @Value("${application.bucket.name}")
    private String bucketName;

    private static final Logger logger = LoggerFactory.getLogger(ImportService.class);

    private S3BucketStorageService s3BucketStorageService;

    private ProductService productService;

    RestTemplate restTemplate;

    CategoryRepository categoryRepository;

    private ModelMapper modelMapper;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    private AmazonS3 amazonS3Client;

    public ImportService(S3BucketStorageService s3BucketStorageService, ProductService productService, RestTemplate restTemplate, CategoryRepository categoryRepository, ModelMapper modelMapper) {
        this.s3BucketStorageService = s3BucketStorageService;
        this.productService = productService;
        this.restTemplate = restTemplate;
        this.categoryRepository = categoryRepository;
        this.modelMapper = modelMapper;
    }

    public Map updateProducts() {
        Map map = productService.getFilteredPageableProducts(null, null, 0, 14, true).getBody();
        List<Product> list = (List)map.get("products");
        list.forEach(o -> {
            String replaced = o.getProductImageUrl().replace("https://antik-pictures.s3.eu-north-1.amazonaws.com/", "");
            String s = this.downloadImage(replaced);
            o.setProductImageUrl(s);
            if (o.getOtherImagesUrl() != null && !o.getOtherImagesUrl().isEmpty()) {
                List<String> images =  o.getOtherImagesUrl().stream().map(otherImageUrl -> {
                    String replacedOther = otherImageUrl.replace("https://antik-pictures.s3.eu-north-1.amazonaws.com/", "");
                    return this.downloadImage(replacedOther);
                }).collect(Collectors.toList());
                o.setOtherImagesUrl(images);
            }
            productService.saveProduct(o);
        });
        return map;
    }

    public List<Product> updateProductImages() {
        List<Product> prdts =  productRepository.findAll().stream()
            .filter(productDAO -> productDAO.getProductImageUrl().contains("antik-spomysl"))
            .map(productDAO1 -> this.convertEntityToDTO1(productDAO1))

            .collect(Collectors.toList());
        prdts.forEach(product -> {
            product.setProductImageUrl(this.getmainImageOnS3(product.getProductImageUrl()));
            if(product.getOtherImagesUrl() != null && !product.getOtherImagesUrl().isEmpty()) {
                product.getOtherImagesUrl().stream().map(s -> this.getmainImageOnS3(s));
            }
            productService.saveProduct(product);
        });
        return prdts;
    }

    public List<Product> importProducts() throws JsonProcessingException {
//        updateProducts();
//        return Collections.emptyList();
        AtomicInteger index = new AtomicInteger();

        productService.deleteAll();
//        https://www.antik-spomysl.cz/kt-get-products.php?page=6
        List<String> urls = new ArrayList<>();
        for (int i = 6; i > 1; i--) {
            urls.add("https://www.antik-spomysl.cz/kt-get-products.php?page=" + i);
        }
        String fooResourceUrl
                = "https://www.antik-spomysl.cz/kt-get-products.php";

//        String fooResourceUrl1
//                = "https://www.antik-spomysl.cz/kt-get-products.php?page=6";
        urls.add(fooResourceUrl);
//        urls.add(fooResourceUrl1);
        HttpHeaders headers = new HttpHeaders();
        headers.add("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/54.0.2840.99 Safari/537.36");
        HttpEntity<String> entity = new HttpEntity<String>("parameters", headers);


        urls.forEach(s -> {
            List<ProductImportDTO> products = new ArrayList<>();
            ResponseEntity<String> rateResponse =
                    restTemplate.exchange(s,
                            HttpMethod.GET, entity, new ParameterizedTypeReference<String>() {
                            });
            String response = rateResponse.getBody().replace("\"status\":\"\"", "\"status\":\"FOR_SALE\"")
                    .replace("dateCreated", "dateCreatedFormat")
                    .replace("lastUpdated", "lastUpdatedFormat")
                    .replace("&#8211;", "-")
                    .replace("\\/", "/");
            ObjectMapper objectMapper = new ObjectMapper();
            TypeReference<List<ProductImportDTO>> listType = new TypeReference<List<ProductImportDTO>>() {
            };

            try {
                List<ProductImportDTO> productsTemp = objectMapper.readValue(response, listType);
                products.addAll(productsTemp);
            } catch (JsonProcessingException e) {
                e.printStackTrace();
            }

            List<Product> realProducts = new ArrayList<>();

            List<Category> allCategories = categoryRepository.findAll();

            products.stream()
                    .forEach(productImportDTO -> {

                        productImportDTO.setUsernameCreation("import");
                        productImportDTO.setUsernameUpdate("import");

                        String[] parts = productImportDTO.getDateCreatedFormat().split("\\.");

                        Instant instant = LocalDateTime.parse("00:00 PM, " + parts[1] + "/" + parts[0] + "/" + parts[2],
                                DateTimeFormatter.ofPattern("hh:mm a, M/d/uuuu", Locale.GERMANY))
                                .atZone(ZoneId.of("Europe/Berlin")).toInstant();

                        productImportDTO.setDateCreated(instant);
                        productImportDTO.setLastUpdated(Instant.now());
                        productImportDTO.setCategories(productImportDTO.getCategories().stream().map(vcategory -> {
                            String output = vcategory.substring(0, 1).toUpperCase() + vcategory.substring(1);
                            if (vcategory.equals("Kamna, krby")) {
                                output = "Kamna,krby";
                            }
                            List<Category> categories = categoryRepository.findByTitle(output);

                            if (categories.size() > 1) {
                                Optional<Category> mainCat = categoryRepository.findByTitleAndParentIdIsNull(vcategory);
                                if (mainCat.isPresent()) {
                                    return mainCat.get().getId();
                                } else {
                                    return vcategory;
                                }
                            } else {
                                if (categories.size() > 0) {
                                    return categories.get(0).getId();
                                } else {
                                    List<Category> cats = categoryRepository.findByTitle(vcategory);
                                    if (cats.size() > 0) {
                                        return cats.get(0).getId();
                                    } else {
                                        return vcategory;
                                    }
                                }
                            }


                        }).collect(Collectors.toList()));

                        productImportDTO.setSubcategories(productImportDTO.getSubcategories().stream().map(subcategorz -> {
                            String upper = subcategorz.substring(0, 1).toUpperCase() + subcategorz.substring(1);
                            List<Category> categories = categoryRepository.findByTitle(upper);
                            if (categories.size() > 1) {
                                Optional<Category> cat;
                                if (productImportDTO.getCategories().size() < 1) {
                                    return subcategorz;
                                } else {
                                    cat = categoryRepository.findByTitleAndParentId(subcategorz, productImportDTO.getCategories().get(0));
                                }
                                if (cat.isPresent()) {
                                    return cat.get().getId();
                                } else {
                                    String output = subcategorz.substring(0, 1).toUpperCase() + subcategorz.substring(1);

                                    Optional<Category> cat1 = categoryRepository.findByTitleAndParentId(output, productImportDTO.getCategories().get(0));

                                    if (cat1.isPresent()) {
                                        return cat1.get().getId();
                                    } else {
                                        Optional<Category> cat2;
                                        if (productImportDTO.getCategories().size() > 1) {
                                            cat2 = categoryRepository.findByTitleAndParentId(output, productImportDTO.getCategories().get(1));
                                        } else {
                                            return output;
                                        }

                                        if (cat2.isPresent()) {
                                            return cat2.get().getId();
                                        } else {
                                            return output;
                                        }
                                    }
                                }
                            } else {
                                if (categories.size() > 0) {
                                    return categories.get(0).getId();
                                } else {
                                    List<Category> subs = categoryRepository.findByTitle(subcategorz);
                                    if (subs.size() > 0) {
                                        return subs.get(0).getId();
                                    } else {
                                        List<Category> resultcat = allCategories.stream().filter(category -> category.getTitle().toLowerCase().contains(subcategorz.toLowerCase())).collect(Collectors.toList());
                                        if (resultcat.size() == 1) {
                                            return resultcat.get(0).getTitle();
                                        } else {
                                            return subcategorz;
                                        }

                                    }
                                }
                            }
                        }).collect(Collectors.toList()));

                        if (productImportDTO.getOtherImagesUrl() != null && !productImportDTO.getOtherImagesUrl().isEmpty()) {
                            List<String> images = productImportDTO.getOtherImagesUrl().stream().map(otherimageurl -> this.getmainImageOnS3(otherimageurl)).collect(Collectors.toList());
                            productImportDTO.setOtherImagesUrl(images);
                        }
//
                        productImportDTO.setProductImageUrl(this.getmainImageOnS3(productImportDTO.getProductImageUrl()));

                        realProducts.add(convertEntityToDTO(productImportDTO));
                        index.getAndIncrement();
                        logger.info(productImportDTO.getCustomId());
                        logger.info("Product number: " + index);
                    });
            productService.addNewProducts(realProducts);
        });

        return null;
    }

    private Product convertEntityToDTO(ProductImportDTO productDAO) {
        Product dto = modelMapper.map(productDAO, Product.class);
        return dto;
    }

    private Product convertEntityToDTO1(ProductDAO productDAO) {
        Product dto = modelMapper.map(productDAO, Product.class);
        return dto;
    }

    public String getmainImageOnS3(String urlString) {
        String imageName = urlString.replace("https://www.antik-spomysl.cz/wp-content/uploads/2023/12/", "");
        return "https://antik-pictures.s3.eu-north-1.amazonaws.com/" + imageName;
    }

    public String downloadImage(String urlString) {
        URL url;
        try {
            url = new URL(urlString);
        } catch (MalformedURLException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        URLConnection uc = null;
        try {
            uc = url.openConnection();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        uc.addRequestProperty("User-Agent",
                              "Mozilla/4.0 (compatible; MSIE 6.0; Windows NT 5.0)");
        try {
            uc.connect();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        try {
            uc.getInputStream();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        BufferedInputStream in = null;
        try {
            in = new BufferedInputStream(uc.getInputStream());
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int n = 0;
        while (true)
        {
            try {
                if (!(-1 != (n=in.read(buf))))
                    break;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            out.write(buf, 0, n);
        }
        String imageName = urlString.replace("https://www.antik-spomysl.cz/wp-content/uploads/2023/12/", "");

        ObjectMetadata metadata = new ObjectMetadata();

        ByteArrayInputStream in2 = new ByteArrayInputStream(out.toByteArray());

        PutObjectResult putObjectResult = amazonS3Client.putObject(bucketName, imageName, in2, metadata);

        try {
            out.close();
            in.close();
            in2.close();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }

        return "https://antik-pictures.s3.eu-north-1.amazonaws.com/" + imageName;
    }
}
