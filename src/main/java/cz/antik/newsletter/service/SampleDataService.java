package cz.antik.newsletter.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.model.CurrencyRatesDAO;
import cz.antik.newsletter.model.Dimension;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;

@Service
public class SampleDataService {

    ProductRepository productRepository;

    CategoryRepository categoryRepository;

    CurrencyRatesRepository currencyRatesRepository;

    public SampleDataService(ProductRepository productRepository, CategoryRepository categoryRepository, CurrencyRatesRepository currencyRatesRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRatesRepository = currencyRatesRepository;
    }

    long l = 1000L;

    private void createCategories() {
        categoryRepository.deleteAll();

        List<String> cats = List.of("Nábytek", "Svítidla", "Obrazy", "Hodiny", "Kamna,krby", "Sochy", "Porcelán, keramika, sklo", "Industriál", "Gramofon, rádio, harmonika", "Stavební prvky", "Ostatní", "Technika" );

        cats.stream().map(s -> new Category(null, s, getClazzName(s), null)).forEach(category -> categoryRepository.save(category));


        List<Category> categories = categoryRepository.findAll();

        categories.stream().forEach(category -> {
            List<Category> subcategories = getSubCategories(category);
            if(Objects.nonNull(subcategories)) {
                subcategories = categoryRepository.saveAll(subcategories);
                category.setSubcategories(subcategories);
                categoryRepository.save(category);
            }

        });
    }

    public void createThousandsOfProducts() {
//        createCategories();
        createCurrency();
//        productRepository.deleteAll();
//        for (int i = 0; i < 20 ; i++) {
//            createProducts();
//        }
    }

    public void createCurrency() {
        CurrencyRatesDAO currencyRatesDAO = new CurrencyRatesDAO();
        currencyRatesDAO.setCurrencyName("CZK_EUR");
        currencyRatesDAO.setValue(24.0);
        currencyRatesRepository.save(currencyRatesDAO);
    }

    public void createProducts() {

        List<Category> categories = categoryRepository.findAll();

        List<ProductDAO> newProducts = new ArrayList<>();
        categories.stream()
            .filter(category -> Objects.isNull(category.getParentId()))
            .filter(category -> Objects.nonNull(category.getId()))
            .forEach(category -> {
                if(Objects.isNull(category.getSubcategories()) || category.getSubcategories().isEmpty()) {
                    newProducts.add(createProduct(category.getId(), null));
                } else {
                    category.getSubcategories().forEach(subcategory -> {
                        newProducts.add(createProduct(category.getId(), subcategory.getId()));
                    });
                }


            });
        productRepository.saveAll(newProducts);
    }

    private ProductDAO createProduct(String rootCategoryId, String subCategoryId) {
        ProductDAO newProduct = new ProductDAO();
        newProduct.setProductImageUrl("https://antik-pictures.s3.eu-north-1.amazonaws.com/IMG_5445-353x470.jpeg");
        newProduct.setOtherImagesUrl(List.of("https://antik-pictures.s3.eu-north-1.amazonaws.com/IMG_6493-768x1024.jpeg", "https://antik-pictures.s3.eu-north-1.amazonaws.com/IMG_6494-scaled-e1689151166333-1024x768.jpeg"));
        newProduct.setPrice(Double.valueOf(5 * this.l));
        newProduct.setCustomId("s00" + this.l);
        newProduct.setDimension(new Dimension(1 * l, 1 * l, 1 * l));
        newProduct.setDescription("jednoduchý popis produktu " + newProduct.getCustomId());
        newProduct.setStatus(getRandomStatus());
        newProduct.setUsageStatus("Použité");
        newProduct.setCountryOfOrigin("CZE");
        newProduct.getCategories().add(rootCategoryId);
        if(Objects.nonNull(newProduct.getSubcategories())) {
            newProduct.getSubcategories().add(subCategoryId);
            newProduct.setTitle(newProduct.getSubcategories().stream()
                                    .filter(s -> Objects.nonNull(s))
                                    .map(s -> categoryRepository.findById(s).get().getTitle())
                                    .collect(Collectors.joining(",")) + " Test " + this.l);
        } else {
            newProduct.setTitle(newProduct.getCategories().stream()
                                    .map(s -> categoryRepository.findById(s).get().getTitle())
                                    .collect(Collectors.joining(",")) + " Test " + this.l);
        }
        newProduct.setUsernameCreation("admin");
        newProduct.setUsernameUpdate("admin");
        newProduct.setPlacement(getRandomProductPlacement());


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

}
