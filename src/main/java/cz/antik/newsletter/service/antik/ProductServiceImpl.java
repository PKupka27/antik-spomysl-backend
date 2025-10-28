package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.SoldProduct;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;
import cz.antik.newsletter.model.payload.response.CustomIdResponse;
import cz.antik.newsletter.model.payload.request.DiscountProductsRequest;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.mappers.ProductMapper;
import cz.antik.newsletter.model.mappers.SoldProductMapper;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.SoldProductRepository;

import lombok.RequiredArgsConstructor;

import static java.lang.Long.parseLong;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    Logger logger = LoggerFactory.getLogger(ProductServiceImpl.class);

    private final ProductRepository productRepository;

    private final CurrencyRatesRepository currencyRatesRepository;

    private final SoldProductRepository soldProductRepository;

    private final ProductMapper productMapper;

    private final SoldProductMapper soldProductMapper;

    @Override
    public Page<Product> search(ProductFilterRequest filter, Pageable pageable, Sort sort) {
        filter.setLoggedIn(isLoggedIn());
        Page<ProductDAO> page = productRepository.search(filter, pageable, sort);
        return page.map(this::convertEntityToDTO);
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
        logger.info("Finding product by custom id " + customId);
        ProductDAO productDAO = productRepository.findByCustomId(customId);
        Product resultProduct = convertEntityToDTO(productDAO);
        return resultProduct;
    }

    @Override
    public Product findById(String id) {
        ProductDAO productDAO = productRepository.findById(id).get();
        Product resultProduct = convertEntityToDTO(productDAO);
        return resultProduct;
    }

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size, boolean fromAdmin) {
        try {
            List<Product> products = new ArrayList<Product>();
            Pageable paging = PageRequest.of(page, size);

            List<ProductPlacement> excludedPlacements = new ArrayList<>();

            // Only anonymous users can’t see RENTALs
            if (!isLoggedIn()) {
                excludedPlacements.add(ProductPlacement.RENTAL);
            }

            Page<ProductDAO> pageTuts;
            if (searchedValue == null) {
                pageTuts = fromAdmin ? productRepository.findByOrderByPublicatedDesc(paging)
                                     : productRepository.findByStatusNotInAndPlacementNotInOrderByPublicatedDesc(List.of(ProductStatus.DRAFT),
                                                                                                                 excludedPlacements, paging);
            } else {
                pageTuts = getData(searchType, searchedValue, paging, fromAdmin, excludedPlacements);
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
    private Page<ProductDAO> getData(String searchType, String searchedValue, Pageable paging, boolean fromAdmin, List<ProductPlacement> excludedPlacements) {
        switch (searchType) {
            case "fulltext":
                return fromAdmin ? productRepository.findByNameOrId(diacriticSensitiveRegex(searchedValue), searchedValue, paging)
                                 : productRepository.findByNameOrIdAndStatusNotAndPlacementNotIn(diacriticSensitiveRegex(searchedValue),
                                                                                               searchedValue, ProductStatus.DRAFT,
                                                                                               excludedPlacements, paging);
            case "category":
                return fromAdmin ? productRepository.findByCategory(searchedValue, paging)
                                 : productRepository.findByCategoryAndStatusNotAndPlacementNotInOrderByPublicatedDesc(searchedValue, ProductStatus.DRAFT,
                                                                                                                    excludedPlacements, paging);
            case "subcategory":
                return fromAdmin ? productRepository.findBySubCategory(searchedValue, paging)
                                 : productRepository.findBySubCategoryAndStatusNotAndPlacementNotIn(searchedValue, ProductStatus.DRAFT,
                                                                                                  excludedPlacements, paging);

            case "status":
                return fromAdmin ? productRepository.findByStatusOrderByPublicatedDesc(ProductStatus.valueOf(searchedValue), paging)
                                 : productRepository.findByStatusAndPlacementNotInOrderByPublicatedDesc(ProductStatus.valueOf(searchedValue),
                                                                                                        excludedPlacements,
                                                                                                        paging);
            case "placement":
                return productRepository.findByPlacementOrderByPublicatedDesc(ProductPlacement.valueOf(searchedValue.toUpperCase()), paging);
            case "person":
                return productRepository.findByUsernameCreationOrUsernameUpdateOrderByPublicatedDesc(searchedValue, searchedValue, paging);
            default:
                return fromAdmin ? productRepository.findByOrderByPublicatedDesc(paging)
                                 : productRepository.findByStatusNotInAndPlacementNotInOrderByPublicatedDesc(List.of(ProductStatus.DRAFT),
                                                                                                             excludedPlacements, paging);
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
        return productRepository.findFirst6ByOrderByPublicatedDesc().stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getSimilarProducts(String category, String customId) {
        return productRepository.findFirst6ByCategoryOrderByPublicatedDesc(category, 6, customId).stream().map(productDAO -> convertEntityToDTO(productDAO))
            .collect(Collectors.toList());
    }

    @Override
    public List<Product> getProductForNews() {
        return productRepository.findNewsProducts(Instant.now().minus(7L, ChronoUnit.DAYS), Instant.now()).stream()
            .map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getSoldProductsForLastWeek() {
        return productRepository.findSoldProductsForLastWeek(Instant.now().minus(7L, ChronoUnit.DAYS), Instant.now()).stream()
            .map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getProductForNewsByCategory(String category) {
        return productRepository.findNewsProductsByCategory(Instant.now().minus(7L, ChronoUnit.DAYS), Instant.now(), category).stream()
            .map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public Product saveProduct(Product product) {
        if(product.getId() == null && productRepository.findByCustomId(product.getCustomId()) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Product already exists");
        } else {
            ProductDAO productDAO = productRepository.save(convertDTOtoEntity(product));
            return convertEntityToDTO(productDAO);
        }
    }

    @Override
    public List<Product> saveProducts(List<Product> products) {
        List<ProductDAO> productDAOs = products.stream().map(this::convertDTOtoEntity).collect(Collectors.toList());
        List<Product> productResult = productRepository.saveAll(productDAOs).stream().map(this::convertEntityToDTO).collect(Collectors.toList());
        return productResult;
    }

    @Override
    public CustomIdResponse getLastCustomId() {
        String lastUsedCustomId = productRepository.findTopByOrderByPublicatedDesc().getCustomId();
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
    public void convertSoldProducts() {
        Instant twoMonthsAgo = Instant.now().minus(60, ChronoUnit.DAYS);
        List<ProductDAO> soldProducts = productRepository.findByStatusAndLastUpdatedBefore(ProductStatus.SOLD, twoMonthsAgo);
        this.soldProductRepository.saveAll(soldProducts.stream()
                                               .map(productDAO -> convertProductToSoldProduct(productDAO)).collect(Collectors.toList()));
        this.productRepository.deleteAll(soldProducts);
    }

    @Override
    public List<Product> discountProducts(DiscountProductsRequest request) {
        List<ProductDAO> discountedProducts = request.getProducts().stream().map(product -> {
            product.setDiscountedPrice(Double.valueOf(Math.round(product.getPrice() - (product.getPrice() * (request.getDiscount() / 100)))));
            product.setLastDiscountValue(request.getDiscount().longValue());
            product.setStatus(ProductStatus.DISCOUNTED);
            product.setPublicated(Instant.now());
            return convertDTOtoEntity(product);
        }).collect(Collectors.toList());

        return productRepository.saveAll(discountedProducts).stream().map(this::convertEntityToDTO).collect(Collectors.toList());
    }

    private SoldProduct convertProductToSoldProduct(ProductDAO product) {
        return soldProductMapper.toDTOFromProduct(product);
    }

    public Product convertEntityToDTO(ProductDAO productDAO) {
        Product dto = productMapper.toDTO(productDAO);
        if (dto.getPrice() != null) {
            dto.setPriceEur(dto.getStatus() == ProductStatus.DISCOUNTED || Objects.nonNull(dto.getDiscountedPrice()) ? dto.getDiscountedPrice() / currencyRatesRepository.findByCurrencyName("CZK_EUR").getValue() : dto.getPrice() / currencyRatesRepository.findByCurrencyName("CZK_EUR").getValue());
        }
        return dto;
    }

    public ProductDAO convertDTOtoEntity(Product product) {
        return productMapper.toDAO(product);
    }


    private boolean isLoggedIn() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
               && authentication.isAuthenticated()
               && !"anonymousUser".equals(authentication.getPrincipal());
    }

}