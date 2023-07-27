package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.model.Dimension;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.model.UsageStatus;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.ProductRepository;

@Service
public class ProductServiceImpl implements ProductService {

    long l = 900L;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    private ModelMapper modelMapper;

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
        List<ProductDAO> resultList = productRepository.saveAll(productDAOS);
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
        ProductDAO productDAO = productRepository.findByCustomId(customId);
        Product resultProduct = convertEntityToDTO(productDAO);
        resultProduct.setSimilarproducts(productRepository.findFirst6ByOrderByDateCreatedDescCategory(resultProduct.getCategories().get(0)).stream()
                                             .map(productDAO1 -> convertEntityToDTO(productDAO1)).collect(Collectors.toList()));
        return resultProduct;
    }

    @Override
    public Page<ProductDAO> findAll(Pageable paging) {
        return productRepository.findAll(paging);
    }

    @Override
    public Page<ProductDAO> findByNameOrId(String customIdOrTitle, Pageable paging) {
        return productRepository.findByNameOrId(customIdOrTitle, paging);
    }

    @Override
    public ResponseEntity<Map<String, Object>> getByCustomIdOrTitle(String customIdOrTitle, int page, int size) {
        try {
            List<ProductDAO> products = new ArrayList<ProductDAO>();
            Pageable paging = PageRequest.of(page, size);

            Page<ProductDAO> pageTuts;
            if (customIdOrTitle == null) {
                pageTuts = productRepository.findAll(paging);
            } else {
                pageTuts = productRepository.findByNameOrId(customIdOrTitle, paging);
            }
            products = pageTuts.getContent();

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

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size) {
        try {
            List<ProductDAO> products = new ArrayList<ProductDAO>();
            Pageable paging = PageRequest.of(page, size);

            Page<ProductDAO> pageTuts;
            if (searchedValue == null) {
                pageTuts = productRepository.findAll(paging);
            } else {
                pageTuts = getData(searchType,searchedValue,paging);
            }
            products = pageTuts.getContent();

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

    private Page<ProductDAO> getData(String searchType, String searchedValue, Pageable paging){
            switch (searchType) {
                case "fulltext":
                    return productRepository.findByNameOrId(searchedValue, paging);
                case "category":
                    return productRepository.findByCategory(searchedValue, paging);
                case "subcategory":
                    return productRepository.findBySubCategory(searchedValue, paging);
                case "status":
                    return productRepository.findByStatus(ProductStatus.valueOf(searchedValue), paging);
            }
            return null;
    }

    @Override
    public void createSampleData() {
//        categoryRepository.deleteAll();

//
//        List<String> cats = List.of("Nábytek", "Svítidla", "Obrazy", "Hodiny", "Kamna,krby", "Sochy", "Porcelán, keramika, sklo", "Industriál", "Gramofon, rádio, harmonika", "Stavební prvky", "Ostatní", "Technika" );
//
//        cats.stream().map(s -> new Category(null, s, getClazzName(s), null)).forEach(category -> categoryRepository.save(category));

        List<Category> categories = categoryRepository.findAll();
//
//        categories.stream().forEach(category -> {
//            List<Category> subcategories = getSubCategories(category);
//            if(Objects.nonNull(subcategories)) {
//                subcategories = categoryRepository.saveAll(subcategories);
//                category.setSubcategories(subcategories);
//                categoryRepository.save(category);
//            }
//
//        });
//
//        categories = categoryRepository.findAll();


        List<ProductDAO> newProducts = new ArrayList<>();
        categories.stream()
            .filter(category -> Objects.isNull(category.getParentId()))
            .forEach(category -> {
                if(Objects.isNull(category.getSubcategories()) || category.getSubcategories().isEmpty()) {
                    newProducts.add(createProduct(category.getId(), null));
                } else {
                    category.getSubcategories().forEach(subcategory -> {
                        newProducts.add(createProduct(category.getId(), subcategory.getId()));
                    });
                }


        });
//        productRepository.deleteAll();
        productRepository.saveAll(newProducts);

        long lo = 0L;
    }

    @Override
    public List<Product> getNewestProducts() {
        return productRepository.findFirst6ByOrderByDateCreatedDesc().stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }

    @Override
    public List<Product> getSimilarProducts(String category) {
        return productRepository.findFirst6ByOrderByDateCreatedDescCategory(category).stream().map(productDAO -> convertEntityToDTO(productDAO)).collect(Collectors.toList());
    }


    private String usernameCreation;

    private String usernameUpdate;

    private ProductDAO createProduct(String rootCategoryId, String subCategoryId) {
        ProductDAO newProduct = new ProductDAO();
        newProduct.setProductImageUrl("https://antik-pictures.s3.eu-north-1.amazonaws.com/IMG_5445-353x470.jpeg");
        newProduct.setOtherImagesUrl(List.of("https://antik-pictures.s3.eu-north-1.amazonaws.com/IMG_6493-768x1024.jpeg", "https://antik-pictures.s3.eu-north-1.amazonaws.com/IMG_6494-scaled-e1689151166333-1024x768.jpeg"));
        newProduct.setPrice(500 * this.l);
        newProduct.setCustomId("s00" + this.l);
        newProduct.setDimension(new Dimension(1 * l,1 * l,1 * l));
        newProduct.setDescription("simple description of " + newProduct.getCustomId());
        newProduct.setStatus(getRandomStatus());
        newProduct.setUsageStatus(UsageStatus.USED);
        newProduct.setCountryOfOrigin("CZE");
        newProduct.getCategories().add(rootCategoryId);
        if(Objects.nonNull(newProduct.getSubcategories()));
        newProduct.getSubcategories().add(subCategoryId);
        newProduct.setUsernameCreation("admin");
        newProduct.setUsernameUpdate("admin");
        newProduct.setPlacement(getRandomProductPlacement());
        newProduct.setTitle(newProduct.getSubcategories().stream().collect(Collectors.joining(",")) + " Test " + this.l);

        this.l = l + 1;
        return newProduct;
    }

    private ProductPlacement getRandomProductPlacement() {
        return ProductPlacement.values()[new Random().nextInt(ProductPlacement.values().length)];
    }

    private ProductStatus getRandomStatus() {
        return ProductStatus.values()[new Random().nextInt(ProductStatus.values().length)];
    }

    private String getClazzName(String s) {
        switch (s) {
            case "Nábytek":
                return "nabytek";
            case "Svítidla":
                return "svitidla";
            case "Obrazy":
                return "obrazy";
            case "Hodiny":
                return "hodiny";
            case "Kamna,krby":
                return "kamna-krby";
            case "Sochy":
                return "sochy";
            case "Porcelán, keramika, sklo":
                return "porcelan-keramika-sklo";
            case "Industriál":
                return "industrial";
            case "Gramofon, rádio, harmonika":
                return "gramofon-radio";
            case "Stavební prvky":
                return "svatebni-prvky";
            case "Ostatní":
                return "ostatni";
            case "Technika":
                return "technika";
        }
        return null;
    }

    private List<Category> getSubCategories(Category s) {
        switch (s.getTitle()) {
            case "Nábytek":
                return List.of("Botník", "Etažér", "Gauč", "Knihovna", "Kolébka", "Komoda", "Krabička", "Kredenc", "Křesla",
                               "Kufr, truhla, bedna", "Lavice", "Ložnice", "Misník",
                               "Noční stolek", "Ostatní", "Police, polička", "Postel",
                               "postýlka","Psací stůl","pult","Regál","sekretář","Skleník",
                               "Skříň","Skříňka","Špajzka","Stojan","Stolička","Stůl a stolek",
                               "Stůl+židle","Toaletka","Tryskaný nábytek","Věšák","Vitrína",
                               "Zrcadlo","Židle").stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Svítidla":
                return List.of("svícny","stojací lampy","ostatní","petrolejové a olejové lampy","industriální světla","Lampy a lampičky","lustry")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Obrazy":
                return List.of("obraz", "Plakát", "olejomalba", "grafika", "pastel", "fotografie")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Hodiny":
                return List.of("Podlahové hodiny", "Nástěnné hodiny", "Ostatní", "Hodiny na řimsu")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Kamna,krby":
                return List.of("Krby a příslušenství", "Kamna", "Topení na elektriku", "Ostatní")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Porcelán, keramika, sklo":
                return List.of("sklo", "Korbel, půllitr", "Džbán a skleničky", "vázy", "karafy", "čajový, kávový servis", "kalamář", "dóza, mísa", "porcelán", "toaletní souprava", "keramika", "kamenina")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Industriál":
                return List.of("Industriální ddekorace", "Lampy a svítidla", "Nábytek", "Stroje")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Gramofon, rádio, harmonika":
                return List.of("Rádio", "Harmonika", "Gramofon")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Stavební prvky":
                return List.of("Architektonický prvek", "Okna, mříže", "Okenice", "Ostatní", "Dveře")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Ostatní":
                return List.of("dřev. dekorace", "ostatní", "textil", "koberce", "kočárek", "příbory", "psací potřeby", "knihy", "kov.dekorace", "klec na ptáky")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
            case "Technika":
                return List.of("ostatní", "Motor", "Fotoaparát", "Zemědělské stroje", "přístroje", "Nářadí", "Váhy", "psací stroje")
                    .stream()
                    .map(s1 -> new Category(s.getId(), s1, null, null))
                    .collect(Collectors.toList());
        }

        return null;


    }

    private Product convertEntityToDTO(ProductDAO productDAO) {
        Product dto = modelMapper.map(productDAO, Product.class);
        return dto;
    }

    private ProductDAO convertDTOtoEntity(Product product) {
        ProductDAO dao = modelMapper.map(product, ProductDAO.class);
        return dao;
    }



}
