package cz.antik.newsletter.service.antik;

import cz.antik.newsletter.model.antik.ProductDAO;
import cz.antik.newsletter.model.antik.ProductStatus;
import cz.antik.newsletter.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class MigrationService {

    private final ProductRepository productRepository;

    @Transactional
    public void migrateQuantities() {
        log.info("Starting data migration for multi-piece logic (v2)...");

        // 1. Identify statuses to set pieces to 1 and clean quantities
        List<ProductStatus> statusesToFix = Arrays.asList(
                ProductStatus.FOR_SALE,
                ProductStatus.DISCOUNTED,
                ProductStatus.DRAFT,
                ProductStatus.TRAITORS,
                ProductStatus.WITHDRAWN
        );

        List<ProductDAO> allProducts = productRepository.findAll();
        List<ProductDAO> productsToUpdate = allProducts.stream()
                .filter(p -> statusesToFix.contains(p.getStatus()))
                .toList();

        log.info("Found {} products in target statuses for migration", productsToUpdate.size());

        for (ProductDAO product : productsToUpdate) {
            // Only set to 1 if it's currently 0 and probably meant to be a single piece
            // Based on user feedback: "set all products in these statuses numberOfPieces to 1"
            if (product.getNumberOfPieces() == 0) {
                product.setNumberOfPieces(1);
            }
            // Clean up reservation-related quantities for these statuses as they should be available
            product.setBookedQuantity(0);
            product.setSoldQuantity(0);
            product.setQuantityToBook(0);
        }

        productRepository.saveAll(productsToUpdate);

        // 2. Handle BOOKED products correctly
        // User says: "well I guess we do not want to set [quantities to 0] for already booked products right ?"
        // So for BOOKED products, we should ensure they have at least 1 bookedQuantity if they were 0-piece single items.
        List<ProductDAO> bookedProducts = allProducts.stream()
                .filter(p -> p.getStatus() == ProductStatus.BOOKED)
                .toList();

        for (ProductDAO product : bookedProducts) {
            // For single-piece items that are booked, numberOfPieces is 0 and bookedQuantity should be 1
            if (product.getNumberOfPieces() == 0 && product.getBookedQuantity() == 0) {
                product.setBookedQuantity(1);
                log.info("Initialized bookedQuantity=1 for BOOKED product {}", product.getId());
            }
        }
        productRepository.saveAll(bookedProducts);

        log.info("Data migration completed successfully.");
    }
}