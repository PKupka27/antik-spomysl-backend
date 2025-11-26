package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.model.antik.SoldProduct;
import cz.antik.newsletter.model.mappers.ProductMapper;
import cz.antik.newsletter.model.mappers.SoldProductMapper;
import cz.antik.newsletter.model.payload.request.DiscountProductsRequest;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;
import cz.antik.newsletter.model.payload.response.CustomIdResponse;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.SoldProductRepository;

import lombok.RequiredArgsConstructor;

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
        ProductFilterRequest f = new ProductFilterRequest();
        f.setCategory(category);
        f.setExcludedCustomId(customId);
        f.setLimit(6);
        f.setLoggedIn(isLoggedIn());

        Pageable pageable = PageRequest.of(0, 6);
        Page<ProductDAO> results = productRepository.search(f, pageable, Sort.by(Sort.Direction.DESC, "publicated"));

        return results.getContent().stream()
            .map(this::convertEntityToDTO)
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
    public CustomIdResponse getLastCustomId(ProductPlacement productPlacement) {
        String prefix = getPrefix(productPlacement);

        ProductDAO latest = productRepository
            .findTopByCustomIdStartingWithOrderByPublicatedDesc(prefix)
            .orElseThrow(() -> new RuntimeException("No products found"));

        String lastUsedCustomId = latest.getCustomId();

        long newCustomId = Long.parseLong(lastUsedCustomId.replace(prefix, ""));
        newCustomId++;

        // Always keep prefix + 5 digits (e.g. S01998)
        String formattedId = String.format("%s%05d", prefix, newCustomId);

        return new CustomIdResponse(formattedId);
    }

    private String getPrefix(ProductPlacement productPlacement) {
        return switch (productPlacement) {
            case RENTAL -> "f";
            case OLD_STORE -> "k";
            case NEW_STORE -> "s";
            default -> null;
        };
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
        Double currency = currencyRatesRepository.findByCurrencyName("CZK_EUR").getValue();
        if (dto.getPrice() != null) {
            dto.setPriceEur(dto.getStatus() == ProductStatus.DISCOUNTED || Objects.nonNull(dto.getDiscountedPrice())
                            ? dto.getDiscountedPrice() / currency : dto.getPrice() / currency);
        }

        if(dto.getBail() != null) {
            dto.setBailEur(dto.getBail() / currency);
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