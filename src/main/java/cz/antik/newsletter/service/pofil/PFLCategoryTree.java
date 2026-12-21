package cz.antik.newsletter.service.pofil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;

/**
 * Strom pofil kategorií v paměti (bez Mongo). Kolekce má cca 6 tis. dokumentů, čte se celá.
 *
 * <p>Jádro přesunu kategorie: {@link #recomputeCategoryIds}. Produkt má v {@code categoryIds} uzávěr předků
 * hlavní i všech vedlejších kategorií; „listy“ = prvky, které nejsou rodičem jiného prvku. Při přesunu se
 * listy hledají podle <b>sjednocené</b> relace (starý i nový rodič), aby výsledek byl stejný i pro produkty,
 * které už byly přepsány (opakování po chybě je bezpečné).
 */
public final class PFLCategoryTree {

    /** Ochrana proti cyklům / poškozeným datům. */
    public static final int MAX_DEPTH = 20;

    private final Map<Integer, PFLCategoryDAO> byId = new LinkedHashMap<>();
    private final Map<Integer, List<Integer>> children = new HashMap<>();

    public PFLCategoryTree(Collection<PFLCategoryDAO> all) {
        if (all != null) {
            for (PFLCategoryDAO c : all) {
                if (c != null && c.getId() != null) {
                    byId.put(c.getId(), c);
                }
            }
        }
        for (PFLCategoryDAO c : byId.values()) {
            if (c.getParentId() != null) {
                children.computeIfAbsent(c.getParentId(), k -> new ArrayList<>()).add(c.getId());
            }
        }
        children.values().forEach(Collections::sort);
    }

    public Map<Integer, PFLCategoryDAO> byId() {
        return Collections.unmodifiableMap(byId);
    }

    public Optional<PFLCategoryDAO> get(Integer id) {
        return Optional.ofNullable(id == null ? null : byId.get(id));
    }

    public Integer parentOf(Integer id) {
        PFLCategoryDAO c = id == null ? null : byId.get(id);
        return c == null ? null : c.getParentId();
    }

    public List<Integer> childrenOf(Integer id) {
        return Collections.unmodifiableList(children.getOrDefault(id, List.of()));
    }

    /** Předci od rodiče ke kořeni. */
    public List<Integer> ancestorsOf(Integer id) {
        List<Integer> result = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        seen.add(id);
        Integer p = parentOf(id);
        while (p != null) {
            if (!seen.add(p) || result.size() >= MAX_DEPTH) {
                throw new IllegalStateException("Cyklus nebo příliš hluboký strom kategorií u #" + id);
            }
            result.add(p);
            p = parentOf(p);
        }
        return result;
    }

    /** Podstrom včetně sebe (BFS): id → hloubka (0 = {@code id}). */
    public LinkedHashMap<Integer, Integer> subtreeWithDepth(Integer id) {
        LinkedHashMap<Integer, Integer> result = new LinkedHashMap<>();
        Deque<Integer> queue = new ArrayDeque<>();
        result.put(id, 0);
        queue.add(id);
        while (!queue.isEmpty()) {
            Integer cur = queue.poll();
            int depth = result.get(cur);
            for (Integer child : childrenOf(cur)) {
                if (result.containsKey(child) || depth + 1 > MAX_DEPTH) {
                    throw new IllegalStateException("Cyklus nebo příliš hluboký strom kategorií pod #" + id);
                }
                result.put(child, depth + 1);
                queue.add(child);
            }
        }
        return result;
    }

    public List<Integer> subtreeIds(Integer id) {
        return new ArrayList<>(subtreeWithDepth(id).keySet());
    }

    /** {@code candidate} leží v podstromu {@code ancestor} (ostře, bez rovnosti). */
    public boolean isDescendant(Integer candidate, Integer ancestor) {
        return candidate != null && !candidate.equals(ancestor) && ancestorsOf(candidate).contains(ancestor);
    }

    /** Uzávěr předků: pro každý list řetěz list → kořen, bez duplicit, v pořadí listů. */
    public static LinkedHashSet<Integer> closure(Collection<Integer> leaves, Function<Integer, Integer> parentOf) {
        LinkedHashSet<Integer> result = new LinkedHashSet<>();
        for (Integer leaf : leaves) {
            Integer cur = leaf;
            int steps = 0;
            while (cur != null) {
                if (!result.add(cur)) {
                    break; // předci už přidáni dřívějším řetězem
                }
                if (++steps > MAX_DEPTH) {
                    throw new IllegalStateException("Cyklus nebo příliš hluboký strom kategorií u #" + leaf);
                }
                cur = parentOf.apply(cur);
            }
        }
        return result;
    }

    /** Prvky {@code ids}, které nejsou rodičem jiného prvku podle žádné z obou relací (pořadí zachováno). */
    public static Set<Integer> leavesOf(Set<Integer> ids, Function<Integer, Integer> parentOf1,
                                        Function<Integer, Integer> parentOf2) {
        Set<Integer> parents = new HashSet<>();
        for (Integer id : ids) {
            Integer p1 = parentOf1.apply(id);
            Integer p2 = parentOf2.apply(id);
            if (p1 != null && !p1.equals(id)) {
                parents.add(p1);
            }
            if (p2 != null && !p2.equals(id)) {
                parents.add(p2);
            }
        }
        LinkedHashSet<Integer> leaves = new LinkedHashSet<>();
        for (Integer id : ids) {
            if (!parents.contains(id)) {
                leaves.add(id);
            }
        }
        return leaves;
    }

    /**
     * Nové {@code categoryIds} produktu po přesunu: uzávěr předků (podle nového stromu) množiny
     * {hlavní kategorie} ∪ listy (podle sjednocené relace), „hlavní řetěz první“, bez duplicit.
     */
    public static List<Integer> recomputeCategoryIds(List<Integer> stored, Integer mainCategoryId,
                                                     Function<Integer, Integer> oldParents,
                                                     Function<Integer, Integer> newParents) {
        LinkedHashSet<Integer> set = new LinkedHashSet<>();
        if (stored != null) {
            stored.stream().filter(java.util.Objects::nonNull).forEach(set::add);
        }
        List<Integer> seeds = new ArrayList<>();
        if (mainCategoryId != null) {
            seeds.add(mainCategoryId);
        }
        seeds.addAll(leavesOf(set, oldParents, newParents));
        return new ArrayList<>(closure(seeds, newParents));
    }
}
