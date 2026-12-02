package cz.antik.newsletter.service.antik;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.Category;
import cz.antik.newsletter.repository.CategoryRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CateogryServiceImplTest {

    @Mock CategoryRepository repository;
    @InjectMocks CateogryServiceImpl service;

    private static Category cat(String id, String parentId, String title, Integer order) {
        Category c = new Category();
        c.setId(id);
        c.setParentId(parentId);
        c.setTitle(title);
        c.setOrder(order);
        return c;
    }

    @Test
    void getAll_rootsByOrder_nullOrderLast_subcategoriesByCzechTitle() {
        Category ostatni = cat("r16", null, "Ostatní", 16);
        Category nabytek = cat("r1", null, "Nábytek", 1);
        Category obrazy = cat("r2", null, "Obrazy", 2);
        Category bezOrder = cat("rX", null, "Aaa bez pořadí", null);
        Category sub = cat("s1", "r1", "Židle", null);

        // podkategorie s order "naopak" – musí se řadit podle title, ne order
        Category chZ = cat("s2", "r1", "Chlebníky", 1);
        Category cZ = cat("s3", "r1", "Čajové stolky", 3);
        Category hZ = cat("s4", "r1", "Hodiny", 2);
        nabytek.setSubcategories(new ArrayList<>(List.of(sub, chZ, cZ, hZ)));

        when(repository.findAll()).thenReturn(new ArrayList<>(List.of(sub, ostatni, bezOrder, obrazy, nabytek)));

        List<Category> result = service.getAllCategories();

        List<Category> roots = result.stream().filter(c -> c.getParentId() == null).toList();
        assertThat(roots).extracting(Category::getId).containsExactly("r1", "r2", "r16", "rX");
        // česká abeceda: Č za C, Ch za H, Ž za Z
        assertThat(nabytek.getSubcategories()).extracting(Category::getTitle)
            .containsExactly("Čajové stolky", "Hodiny", "Chlebníky", "Židle");
    }

    @Test
    void create_withoutParent_createsRootWithClassNameAndOrder() {
        when(repository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        Category req = cat(null, null, "Stavební prvky", 7);
        req.setTitleEn("Building elements");
        req.setClassName("svatebni-prvky");
        req.setIconUrl("https://cdn/x/stavebni-prvky.png");

        Category saved = service.createCategory(req);

        assertThat(saved.getParentId()).isNull();
        assertThat(saved.getClassName()).isEqualTo("svatebni-prvky");
        assertThat(saved.getOrder()).isEqualTo(7);
        assertThat(saved.getTitleEn()).isEqualTo("Building elements");
        assertThat(saved.getIconUrl()).endsWith("/stavebni-prvky.png");
        verify(repository, never()).findById(anyString());
    }

    @Test
    void create_subcategory_copiesTranslationsButNotOrderOrIcons() {
        Category parent = cat("r1", null, "Nábytek", 1);
        when(repository.findById("r1")).thenReturn(Optional.of(parent));
        when(repository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        Category req = cat(null, "r1", "Židle", 5);
        req.setTitleDe("Stühle");
        req.setClassName("zidle");
        req.setIconUrl("https://cdn/zidle.png");

        Category saved = service.createCategory(req);

        assertThat(saved.getTitleDe()).isEqualTo("Stühle");
        assertThat(saved.getClassName()).isEqualTo("zidle");
        assertThat(saved.getOrder()).isNull();
        assertThat(saved.getIconUrl()).isNull();
        assertThat(parent.getSubcategories()).contains(saved);
    }

    @Test
    void create_withMissingParent_throws404() {
        when(repository.findById("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createCategory(cat(null, "nope", "X", null)))
            .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void update_root_noNpe_savesIconAndOrder_blankHoverClears() {
        Category root = cat("r1", null, "Nábytek", 1);
        root.setIconHoverUrl("https://cdn/old-hover.png");
        when(repository.findById("r1")).thenReturn(Optional.of(root));
        when(repository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        Category req = new Category();
        req.setOrder(3);
        req.setIconUrl("https://cdn/nabytek.png");
        req.setIconHoverUrl("");

        Category saved = service.updateCategory(req, "r1");

        assertThat(saved.getOrder()).isEqualTo(3);
        assertThat(saved.getIconUrl()).isEqualTo("https://cdn/nabytek.png");
        assertThat(saved.getIconHoverUrl()).isNull();
        assertThat(saved.getTitle()).isEqualTo("Nábytek");
        verify(repository).save(root);
    }

    @Test
    void update_subcategory_ignoresOrderAndIcons_updatesParentCopy() {
        Category parent = cat("r1", null, "Nábytek", 1);
        Category sub = cat("s1", "r1", "Zidle", null);
        Category subCopy = cat("s1", "r1", "Zidle", null);
        parent.setSubcategories(new ArrayList<>(List.of(subCopy)));
        when(repository.findById("s1")).thenReturn(Optional.of(sub));
        when(repository.findById("r1")).thenReturn(Optional.of(parent));
        when(repository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        Category req = cat(null, null, "Židle", 9);
        req.setIconUrl("https://cdn/zidle.png");
        req.setTitleEn("Chairs");

        Category saved = service.updateCategory(req, "s1");

        assertThat(saved.getTitle()).isEqualTo("Židle");
        assertThat(saved.getTitleEn()).isEqualTo("Chairs");
        assertThat(saved.getOrder()).isNull();
        assertThat(saved.getIconUrl()).isNull();
        assertThat(saved.getParentId()).isEqualTo("r1");
        assertThat(subCopy.getTitle()).isEqualTo("Židle");
        assertThat(subCopy.getTitleEn()).isEqualTo("Chairs");
        verify(repository).save(parent);
    }

    @Test
    void delete_rootWithChild_throws409() {
        Category root = cat("r1", null, "Nábytek", 1);
        root.setSubcategories(new ArrayList<>(List.of(cat("s1", "r1", "Židle", null))));
        when(repository.findById("r1")).thenReturn(Optional.of(root));

        assertThatThrownBy(() -> service.deleteById("r1"))
            .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(repository, never()).deleteById(anyString());
    }

    @Test
    void delete_emptyRoot_deletes() {
        when(repository.findById("r1")).thenReturn(Optional.of(cat("r1", null, "Nábytek", 1)));
        service.deleteById("r1");
        verify(repository).deleteById("r1");
    }

    @Test
    void delete_subcategory_removesFromParent() {
        Category parent = cat("r1", null, "Nábytek", 1);
        Category sub = cat("s1", "r1", "Židle", null);
        parent.setSubcategories(new ArrayList<>(List.of(sub)));
        when(repository.findById("s1")).thenReturn(Optional.of(sub));
        when(repository.findById("r1")).thenReturn(Optional.of(parent));

        service.deleteById("s1");

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getSubcategories()).isEmpty();
        verify(repository).deleteById("s1");
    }
}
