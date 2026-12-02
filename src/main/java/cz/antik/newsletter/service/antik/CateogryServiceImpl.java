package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.Category;
import cz.antik.newsletter.repository.CategoryRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CateogryServiceImpl implements CategoryService {

    Logger logger = LoggerFactory.getLogger(CateogryServiceImpl.class);

    private static final Collator CS_COLLATOR = Collator.getInstance(new Locale("cs"));

    /** Podle českého title, null-safe (null title na konec). */
    static final Comparator<Category> BY_TITLE = Comparator.comparing(
        Category::getTitle, Comparator.nullsLast((a, b) -> CS_COLLATOR.compare(a, b)));

    /** Kořeny: podle order vzestupně (null na konec), pak podle českého title. */
    static final Comparator<Category> BY_ORDER_THEN_TITLE = Comparator
        .comparing(Category::getOrder, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
        .thenComparing(BY_TITLE);

    private final CategoryRepository categoryRepository;

    @Override
    public List<Category> getAllCategories() {
        List<Category> categories = new ArrayList<>(categoryRepository.findAll());
        // Podkategorie mají order == null, takže skončí za kořeny; FE si kořeny vyfiltruje a pořadí zachová.
        categories.sort(BY_ORDER_THEN_TITLE);
        for (Category category : categories) {
            if (category.getSubcategories() != null) {
                // nullsLast: osiřelý @DBRef se načte jako null
                List<Category> subs = new ArrayList<>(category.getSubcategories());
                subs.sort(Comparator.nullsLast(BY_TITLE));
                category.setSubcategories(subs);
            }
        }
        return categories;
    }

    @Override
    public Category createCategory(Category category) {
        if (isBlank(category.getParentId())) {
            Category root = new Category();
            copyCommonFields(category, root);
            root.setOrder(category.getOrder());
            root.setIconUrl(blankToNull(category.getIconUrl()));
            root.setIconHoverUrl(blankToNull(category.getIconHoverUrl()));
            root.setParentId(null);
            return categoryRepository.save(root);
        }

        Optional<Category> parentCat = categoryRepository.findById(category.getParentId());
        if (parentCat.isPresent()) {
            Category newCat = new Category();
            copyCommonFields(category, newCat);
            newCat.setParentId(category.getParentId());
            // order / ikony jsou jen pro kořeny
            newCat = categoryRepository.save(newCat);

            parentCat.get().getSubcategories().add(newCat);
            categoryRepository.save(parentCat.get());
            return newCat;
        } else {
            logger.info("Category with id: {} does not exist", category.getParentId());
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", category.getParentId()));
        }
    }

    @Override
    public Category updateCategory(Category category, String id) {
        Optional<Category> categoryToEdit = categoryRepository.findById(id);
        if (categoryToEdit.isEmpty()) {
            logger.info("Category with id: {} does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", id));
        }

        Category cat = categoryToEdit.get();
        boolean isRoot = isBlank(cat.getParentId());
        applyUpdate(category, cat, isRoot);

        if (!isRoot) {
            categoryRepository.findById(cat.getParentId()).ifPresent(parent -> {
                if (parent.getSubcategories() != null) {
                    parent.getSubcategories().stream()
                        .filter(c -> c != null && cat.getId().equals(c.getId()))
                        .forEach(c -> applyUpdate(category, c, false));
                }
                categoryRepository.save(parent);
            });
        }
        // parentId se v tomto ticketu nemění
        return categoryRepository.save(cat);
    }

    @Override
    public void deleteById(String id) {
        Optional<Category> categoryToDelete = categoryRepository.findById(id);
        if (categoryToDelete.isEmpty()) {
            logger.info("Category with id: {} does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", id));
        }

        Category cat = categoryToDelete.get();
        if (isBlank(cat.getParentId())) {
            if (cat.getSubcategories() != null && !cat.getSubcategories().isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT,
                    String.format("Category with id: %s has subcategories and cannot be deleted", id));
            }
            categoryRepository.deleteById(id);
            return;
        }

        categoryRepository.findById(cat.getParentId()).ifPresent(parent -> {
            parent.getSubcategories().removeIf(c -> c != null && cat.getId().equals(c.getId()));
            categoryRepository.save(parent);
        });
        categoryRepository.deleteById(id);
    }

    private static void copyCommonFields(Category from, Category to) {
        to.setTitle(from.getTitle());
        to.setTitleEn(from.getTitleEn());
        to.setTitleDe(from.getTitleDe());
        to.setTitleFr(from.getTitleFr());
        to.setClassName(from.getClassName());
    }

    /** Nastaví jen pole, která request posílá (!= null). Prázdná URL ikony = vymazání (null). */
    private static void applyUpdate(Category from, Category to, boolean isRoot) {
        if (from.getTitle() != null) to.setTitle(from.getTitle());
        if (from.getTitleEn() != null) to.setTitleEn(from.getTitleEn());
        if (from.getTitleDe() != null) to.setTitleDe(from.getTitleDe());
        if (from.getTitleFr() != null) to.setTitleFr(from.getTitleFr());
        if (from.getClassName() != null) to.setClassName(from.getClassName());
        if (isRoot) {
            if (from.getOrder() != null) to.setOrder(from.getOrder());
            if (from.getIconUrl() != null) to.setIconUrl(blankToNull(from.getIconUrl()));
            if (from.getIconHoverUrl() != null) to.setIconHoverUrl(blankToNull(from.getIconHoverUrl()));
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String blankToNull(String s) {
        return isBlank(s) ? null : s;
    }
}
