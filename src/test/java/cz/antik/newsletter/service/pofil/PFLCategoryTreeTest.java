package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Čistá logika stromu a přepočtu categoryIds při přesunu. Strom: 1 ← 2 ← {3 ← 5, 4}; 100 ← 101. */
class PFLCategoryTreeTest {

    static PFLCategoryDAO cat(int id, Integer parent) {
        return PFLCategoryDAO.builder().id(id).parentId(parent).nameCs("Kat " + id).build();
    }

    static final PFLCategoryTree TREE = new PFLCategoryTree(List.of(
        cat(1, null), cat(2, 1), cat(3, 2), cat(4, 2), cat(5, 3), cat(100, null), cat(101, 100)));

    /** Přesun kategorie 3 pod 101. */
    static final Function<Integer, Integer> OLD = TREE::parentOf;
    static final Function<Integer, Integer> NEW = id -> id == 3 ? Integer.valueOf(101) : TREE.parentOf(id);

    static List<Integer> move(List<Integer> stored, Integer main) {
        return PFLCategoryTree.recomputeCategoryIds(stored, main, OLD, NEW);
    }

    @Test
    void ancestorsSubtreeChildren() {
        assertThat(TREE.ancestorsOf(5)).containsExactly(3, 2, 1);
        assertThat(TREE.ancestorsOf(1)).isEmpty();
        assertThat(TREE.childrenOf(2)).containsExactly(3, 4);
        assertThat(TREE.subtreeIds(2)).containsExactly(2, 3, 4, 5);
        assertThat(TREE.subtreeWithDepth(2)).isEqualTo(Map.of(2, 0, 3, 1, 4, 1, 5, 2));
        assertThat(TREE.parentOf(999)).isNull();
    }

    @Test
    void isDescendant_detectsCycle() {
        // přesun 3 pod 5 → 5 je potomek 3 → zakázáno
        assertThat(TREE.isDescendant(5, 3)).isTrue();
        assertThat(TREE.isDescendant(3, 3)).isFalse();
        assertThat(TREE.isDescendant(101, 3)).isFalse();
        assertThat(TREE.isDescendant(4, 3)).isFalse();
    }

    @Test
    void ancestorsOf_cycleInData_throws() {
        PFLCategoryTree broken = new PFLCategoryTree(List.of(cat(7, 8), cat(8, 7)));
        assertThatThrownBy(() -> broken.ancestorsOf(7)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void closureAndLeaves() {
        assertThat(PFLCategoryTree.closure(List.of(5, 4), TREE::parentOf)).containsExactly(5, 3, 2, 1, 4);
        assertThat(PFLCategoryTree.leavesOf(new java.util.LinkedHashSet<>(List.of(5, 3, 2, 1, 4)), OLD, NEW))
            .containsExactly(5, 4);
    }

    @Test
    void recompute_mainWithExtraBranch_keepsExtraAncestors() {
        // main=5, extra=4 → extra větev 4→2→1 zůstává
        assertThat(move(List.of(5, 3, 2, 1, 4), 5)).containsExactly(5, 3, 101, 100, 4, 2, 1);
    }

    @Test
    void recompute_mainOnly_dropsOldAncestors() {
        assertThat(move(List.of(5, 3, 2, 1), 5)).containsExactly(5, 3, 101, 100);
    }

    @Test
    void recompute_extraIsMovedCategory() {
        // main=4, extra=3
        assertThat(move(List.of(4, 2, 1, 3), 4)).containsExactly(4, 2, 1, 3, 101, 100);
    }

    @Test
    void recompute_isIdempotent() {
        List<List<Integer>> inputs = List.of(
            List.of(5, 3, 2, 1, 4), List.of(5, 3, 2, 1), List.of(4, 2, 1, 3));
        List<Integer> mains = List.of(5, 5, 4);
        for (int i = 0; i < inputs.size(); i++) {
            List<Integer> once = move(inputs.get(i), mains.get(i));
            List<Integer> twice = move(new ArrayList<>(once), mains.get(i));
            assertThat(twice).as("vstup %s", inputs.get(i)).isEqualTo(once);
        }
    }

    @Test
    void recompute_extraEqualToAncestorOfMain_behavesAsWithoutExtra() {
        // extra=2 je předek hlavní 5 → stejné jako bez extra
        assertThat(move(List.of(5, 3, 2, 1, 2), 5)).isEqualTo(move(List.of(5, 3, 2, 1), 5));
        assertThat(move(List.of(5, 3, 1, 2), 5)).containsExactly(5, 3, 101, 100);
    }

    @Test
    void recompute_unaffectedProduct_isUnchanged() {
        // produkt mimo podstrom přesouvané kategorie se nezmění
        assertThat(move(List.of(4, 2, 1), 4)).containsExactly(4, 2, 1);
    }
}
