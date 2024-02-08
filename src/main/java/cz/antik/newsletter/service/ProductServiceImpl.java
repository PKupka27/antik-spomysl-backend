package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.CustomIdResponse;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;

import static java.lang.Long.parseLong;

@Service
public class ProductServiceImpl implements ProductService {

    ProductRepository productRepository;

    CategoryRepository categoryRepository;

    private ModelMapper modelMapper;

    private final CurrencyRatesRepository currencyRatesRepository;

    private final S3BucketStorageService s3BucketStorageService;


    public ProductServiceImpl(ProductRepository productRepository, CategoryRepository categoryRepository, ModelMapper modelMapper,
                              CurrencyRatesRepository currencyRatesRepository, S3BucketStorageService s3BucketStorageService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.modelMapper = modelMapper;
        this.currencyRatesRepository = currencyRatesRepository;
        this.s3BucketStorageService = s3BucketStorageService;
    }

    @Override
    public List<Product> getNewProducts() {
        return productRepository.findAll()
            .stream()
            .map(productDAO ->
                     new Product(
                         productDAO.getTitle(),
                         productDAO.getPrice(),
                         productDAO.getLinkToProduct(),
                         productDAO.getProductImageUrl(),
                         productDAO.getCategory(),
                         productDAO.getCustomId()))
            .collect(Collectors.toList());
    }

    @Override
    public List<Product> addNewProducts(List<Product> products) {
        List<ProductDAO> productDAOS = products.stream().map(product -> convertDTOtoEntity(product)).collect(Collectors.toList());
        productRepository.saveAll(productDAOS);
        return products;
    }

    @Override
    public List<Product> findProductByCategory(String category) {
        return productRepository.findByCategory(category).stream()
            .map(p -> convertEntityToDTO(p))
            .collect(Collectors.toList());
    }

    @Override
    public Product findByCustomId(String customId) {
        ProductDAO productDAO = productRepository.findByCustomId(customId).get(0);
        Product resultProduct = convertEntityToDTO(productDAO);
        if (!resultProduct.getCategories().isEmpty()) {
        resultProduct.setSimilarproducts(productRepository.findFirst6ByCategoryOrderByDateCreatedDesc(resultProduct.getCategories().get(0), 6).stream()
                                             .map(productDAO1 -> convertEntityToDTO(productDAO1)).collect(Collectors.toList()));
        }
        return resultProduct;
    }

    @Override
    public Product findById(String id) {
        ProductDAO productDAO = productRepository.findById(id).get();
        Product resultProduct = convertEntityToDTO(productDAO);
        if (!resultProduct.getCategories().isEmpty()) {
            resultProduct.setSimilarproducts(productRepository.findFirst6ByCategoryOrderByDateCreatedDesc(resultProduct.getCategories().get(0), 6).stream()
                                                 .map(productDAO1 -> convertEntityToDTO(productDAO1)).collect(Collectors.toList()));
        }
        return resultProduct;
    }

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size, boolean fromAdmin) {
        try {
            List<Product> products = new ArrayList<Product>();
            Pageable paging = PageRequest.of(page, size);

            Page<ProductDAO> pageTuts;
            if (searchedValue == null) {
                pageTuts = fromAdmin ? productRepository.findByOrderByDateCreatedDesc(paging)
                                     : productRepository.findByStatusNotInAndPlacementNotInOrderByDateCreatedDesc(List.of(ProductStatus.DRAFT),
                                                                                                                  List.of(ProductPlacement.RENTAL), paging);
            } else {
                pageTuts = getData(searchType, searchedValue, paging, fromAdmin);
            }
            products = pageTuts.getContent().stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("products", products);
            response.put("currentPage", pageTuts.getNumber());
            response.put("totalItems", pageTuts.getTotalElements());
            response.put("totalPages", pageTuts.getTotalPages());

            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(null, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // Depending on searchType returns data
    // if request is not fromAdmin data reduced for products which does not have DRAFT status and RENTAL placement
    // fulltext is searching by customId or title
    // category is searching by category id
    // subcategory searching by subcategory id
    // status is searching by status
    private Page<ProductDAO> getData(String searchType, String searchedValue, Pageable paging, boolean fromAdmin) {
        switch (searchType) {
            case "fulltext":
                return fromAdmin ? productRepository.findByNameOrId(diacriticSensitiveRegex(searchedValue), searchedValue, paging)
                                 : productRepository.findByNameOrIdAndStatusNotAndPlacementNot(diacriticSensitiveRegex(searchedValue),
                                                                                               searchedValue, ProductStatus.DRAFT,
                                                                                               ProductPlacement.RENTAL, paging);
            case "category":
                return fromAdmin ? productRepository.findByCategory(searchedValue, paging)
                                 : productRepository.findByCategoryAndStatusNotAndPlacementNotOrderByDateCreatedDesc(searchedValue, ProductStatus.DRAFT,
                                                                                                                     ProductPlacement.RENTAL, paging);
            case "subcategory":
                return fromAdmin ? productRepository.findBySubCategory(searchedValue, paging)
                                 : productRepository.findBySubCategoryAndStatusNotAndPlacementNot(searchedValue, ProductStatus.DRAFT,
                                                                                                  ProductPlacement.RENTAL, paging);

            case "status":
                return fromAdmin ? productRepository.findByStatusOrderByDateCreatedDesc(ProductStatus.valueOf(searchedValue), paging)
                                 : productRepository.findByStatusAndPlacementNotInOrderByDateCreatedDesc(ProductStatus.valueOf(searchedValue), List.of(ProductPlacement.RENTAL),
                                                                                   paging);
            default:
                return fromAdmin ? productRepository.findByOrderByDateCreatedDesc(paging)
                                 : productRepository.findByStatusNotInAndPlacementNotInOrderByDateCreatedDesc(List.of(ProductStatus.DRAFT),
                                                                                                              List.of(ProductPlacement.RENTAL), paging);
        }
    }

    public static String diacriticSensitiveRegex(String input) {
        if (input == null) {
            return null;
        }

        return input
            .replaceAll("a", "[aáàäâ]")
            .replaceAll("A", "[Aaáàäâ]")
            .replaceAll("e", "[eéëèě]")
            .replaceAll("E", "[Eeéëèě]")
            .replaceAll("i", "[iíïì]")
            .replaceAll("I", "[Iiíïì]")
            .replaceAll("o", "[oóöò]")
            .replaceAll("O", "[Ooóöò]")
            .replaceAll("u", "[uüúùů]")
            .replaceAll("U", "[Uüúùů]")
            .replaceAll("y", "[yý]")
            .replaceAll("Y", "[Yý]")
            .replaceAll("s", "[sš]")
            .replaceAll("S", "[Sš]")
            .replaceAll("c", "[cč]")
            .replaceAll("C", "[Cč]")
            .replaceAll("r", "[rř]")
            .replaceAll("R", "[Rř]")
            .replaceAll("z", "[zž]")
            .replaceAll("Z", "[Zž]")
            .replaceAll("n", "[nň]")
            .replaceAll("N", "[Nň]")
            .replaceAll("d", "[dď]")
            .replaceAll("D", "[Dď]")
            .replaceAll("t", "[tť]")
            .replaceAll("T", "[Tť]");
    }

    @Override
    public List<Product> getNewestProducts() {
        return productRepository.findFirst6ByOrderByDateCreatedDesc().stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getSimilarProducts(String category) {
        return productRepository.findFirst6ByCategoryOrderByDateCreatedDesc(category, 6).stream().map(productDAO -> convertEntityToDTO(productDAO))
            .collect(Collectors.toList());
    }

    @Override
    public List<Product> getProductForNews() {
        return productRepository.findNewsProducts(Instant.now().minus(7L, ChronoUnit.DAYS), Instant.now()).stream()
            .map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getProductForNewsByCategory(String category) {
        return productRepository.findNewsProductsByCategory(Instant.now().minus(7L, ChronoUnit.DAYS), Instant.now(), category).stream()
            .map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public Product saveProduct(Product product) {
        ProductDAO productDAO = productRepository.save(convertDTOtoEntity(product));
        return convertEntityToDTO(productDAO);
    }

    @Override
    public List<Product> saveProducts(List<Product> products) {
        List<ProductDAO> productDAOs = products.stream().map(this::convertDTOtoEntity).collect(Collectors.toList());
        List<Product> productResult = productRepository.saveAll(productDAOs).stream().map(this::convertEntityToDTO).collect(Collectors.toList());
        return productResult;
    }

    @Override
    public void deleteByCustomId(String customId) {
        this.productRepository.deleteByCustomId(customId);
    }

    @Override
    public CustomIdResponse getLastCustomId() {
        String lastUsedCustomId = productRepository.findTopByOrderByDateCreatedDesc().getCustomId();
        long newCustomId = parseLong(lastUsedCustomId.replace("s", ""));
        newCustomId++;
        CustomIdResponse customIdResponse = new CustomIdResponse("s" + newCustomId);
        return customIdResponse;
    }

    @Override
    public void deleteProducts(List<Product> products) {
        this.productRepository.deleteAll(products.stream().map(this::convertDTOtoEntity).collect(Collectors.toList()));
    }

    @Override
    public void deleteAll() {
        this.productRepository.deleteAll();
    }

    @Override
    public void importProducts(List<Product> products) {
        products.stream().map(product -> {
            product.setProductImageUrl(this.s3BucketStorageService.downloadImage(product.getProductImageUrl()));
            product.setOtherImagesUrl(product.getOtherImagesUrl()
                .stream()
                .map(p -> this.s3BucketStorageService.downloadImage(p))
                .collect(Collectors.toList()));
            return product;
        });

        this.productRepository.saveAll(products.stream().map(product -> convertDTOtoEntity(product)).collect(Collectors.toList()));
    }


    private Product convertEntityToDTO(ProductDAO productDAO) {
        Product dto = modelMapper.map(productDAO, Product.class);
        if (dto.getPrice() != null) {
            dto.setPriceEur(dto.getPrice() / currencyRatesRepository.findByCurrencyName("CZK_EUR").getValue());
        }
        return dto;
    }

    private ProductDAO convertDTOtoEntity(Product product) {
        ProductDAO dao = modelMapper.map(product, ProductDAO.class);
        return dao;
    }


}
