package cz.antik.newsletter.wp;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

@Service
public class ScrapeService {

    private static final int CONCURRENCY = 4;
    private static final int MAX_IN_FLIGHT = 16;
    private static final long PER_TASK_TIMEOUT_SEC = 45;

    private final ExecutorService pool = Executors.newFixedThreadPool(CONCURRENCY, r -> {
        Thread t = new Thread(r);
        t.setName("scrape-" + t.getId());
        t.setDaemon(true);
        return t;
    });

    /** Bounded-concurrency scraper (no queue overflows). */
    public List<ProductDetail> scrapeProtected(List<String> urls, WpAuthSession session) {
        if (urls == null || urls.isEmpty()) return List.of();

        ExecutorCompletionService<ProductDetail> ecs = new ExecutorCompletionService<>(pool);
        List<ProductDetail> results = new ArrayList<>(urls.size());

        int submitted = 0, completed = 0;
        while (submitted < urls.size() && (submitted - completed) < MAX_IN_FLIGHT) {
            int finalSubmitted = submitted;
            ecs.submit(() -> safeOne(urls.get(finalSubmitted), session));
            submitted++;
        }
        while (completed < urls.size()) {
            try {
                Future<ProductDetail> f = ecs.take();
                results.add(getWithTimeout(f, PER_TASK_TIMEOUT_SEC));
            } catch (Exception e) {
                results.add(ProductDetail.error("unknown", "Exec error: " + e.getMessage()));
            }
            completed++;
            if (submitted < urls.size()) {
                int finalSubmitted1 = submitted;
                ecs.submit(() -> safeOne(urls.get(finalSubmitted1), session));
                submitted++;
            }
        }
        return results;
    }

    private ProductDetail getWithTimeout(Future<ProductDetail> f, long timeoutSec) {
        try { return f.get(timeoutSec, TimeUnit.SECONDS); }
        catch (TimeoutException te) { f.cancel(true); return ProductDetail.error("unknown", "Timeout after " + timeoutSec + "s"); }
        catch (Exception e) { return ProductDetail.error("unknown", e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }

    private ProductDetail safeOne(String url, WpAuthSession session) {
        try { return scrapeOne(url, session); }
        catch (Exception e) { return ProductDetail.error(url, e.getMessage()); }
    }

    /** Extracts id, rozmery, popis, kauce, pocetKusu, mainImage, otherImages from a detail page. */
    public ProductDetail scrapeOne(String url, WpAuthSession session) throws IOException {
        Document doc = session.get(url);

        String title = tx(doc.selectFirst("h1"));

        // Top-left info table
        Element topInfoTable = doc.select("div.col-md-4 table.detail__info").first();
        // Bottom-left pricing/availability table
        Element bottomInfoTable = doc.select("div.detail__bottom div.col-md-4 table.detail__info").first();
        String id = firstNonBlank(
            findValueByLabel(topInfoTable, "ID:"),
            findValueByLabel(topInfoTable, "^ID\\s*:?$")
        );

        String rozmery = firstNonBlank(
            findValueByLabel(topInfoTable, "Rozměry:"),
            findValueByLabel(topInfoTable, "^Rozm[ěe]ry\\s*:?$")
        );

        String popis = firstNonBlank(
            tx(doc.selectFirst(".entry-content p")),
            tx(doc.selectFirst(".detail .content__header + .detail__body .entry-content p")),
            tx(doc.selectFirst("article .entry-content p")),
            tx(doc.selectFirst("main .entry-content p")),
            title
        );

        String kauce = firstNonBlank(
            findValueByLabel(bottomInfoTable, "Kauce:"),
            findValueByLabel(bottomInfoTable, "^Kauce\\s*:?$")
        );

        // NEW: Počet kusů (raw string, e.g., "1 ks")
        String pocetKusu = firstNonBlank(
            findValueByLabel(bottomInfoTable, "Počet kusů celkem:"),
            findValueByLabel(bottomInfoTable, "(?i)^Počet.*kusů.*")
        );

        // --- Images split: main vs side thumbs ---
        // Main (bigger) image is in .detail__image a[href] (preferred)
        String mainImage = null;
        Element mainA = doc.selectFirst(".detail__image a[href]");
        if (mainA != null) {
            mainImage = emptyToNull(mainA.absUrl("href"));
            if (mainImage == null) mainImage = emptyToNull(mainA.attr("href"));
        }
        // Fallback: main <img>
        if (mainImage == null) {
            Element mainImg = doc.selectFirst(".detail__image img[src]");
            if (mainImg != null) {
                mainImage = emptyToNull(mainImg.absUrl("src"));
                if (mainImage == null) mainImage = emptyToNull(mainImg.attr("src"));
            }
        }

        // Side images in .detail__images
        LinkedHashSet<String> other = new LinkedHashSet<>();
        for (Element a : doc.select(".detail__images a[href]")) {
            String href = a.absUrl("href");
            if (href.isBlank()) href = a.attr("href");
            if (!href.isBlank()) other.add(href);
        }
        // Fallback: collect side <img> src
        if (other.isEmpty()) {
            for (Element img : doc.select(".detail__images img[src]")) {
                String src = img.absUrl("src");
                if (src.isBlank()) src = img.attr("src");
                if (!src.isBlank()) other.add(src);
            }
        }
        // Safety: if structure missing, fall back to all visible images, excluding main
        if (other.isEmpty()) {
            for (Element img : doc.select(".detail img[src]")) {
                String src = img.absUrl("src");
                if (src.isBlank()) src = img.attr("src");
                if (!src.isBlank() && !src.equals(mainImage)) other.add(src);
            }
        }

        return new ProductDetail(
            url,
            title,                 // <-- NEW
            id,
            rozmery,
            popis,
            kauce,
            pocetKusu,
            mainImage,
            new ArrayList<>(other),
            null
        );

    }

    // ---- small DOM helpers ----
    private static String findValueByLabel(Element table, String labelExactOrRegex) {
        if (table == null) return "";
        for (Element tr : table.select("tr")) {
            var tds = tr.select("td");
            if (tds.size() >= 2) {
                String label = norm(tx(tds.get(0)));
                boolean regex = labelExactOrRegex.contains("^") || labelExactOrRegex.contains("$") || labelExactOrRegex.contains("[") || labelExactOrRegex.contains("(?i)");
                boolean match = regex ? label.matches(labelExactOrRegex) : label.equalsIgnoreCase(norm(labelExactOrRegex));
                if (match) {
                    String value = norm(tx(tds.get(1)));
                    if (!value.isBlank()) return value;
                    String links = tds.get(1).select("a").stream()
                        .map(Element::text).map(ScrapeService::norm)
                        .filter(s -> !s.isBlank()).collect(Collectors.joining(", "));
                    return links;
                }
            }
        }
        return "";
    }

    private static String tx(Element e) { return e == null ? "" : e.text(); }
    private static String norm(String s) { return s == null ? "" : s.replace('\u00A0',' ').trim().replaceAll("\\s+"," "); }
    private static String firstNonBlank(String... xs) { for (String x : xs) if (x != null && !x.isBlank()) return x.trim(); return ""; }
    private static String emptyToNull(String s) { return (s == null || s.isBlank()) ? null : s; }
}