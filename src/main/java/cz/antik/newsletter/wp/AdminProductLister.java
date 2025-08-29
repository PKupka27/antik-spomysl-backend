package cz.antik.newsletter.wp;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class AdminProductLister {

    private final String adminListUrl; // e.g. "http://pujcovna-spomysl.cz/wp-admin/edit.php?post_type=approduct"

    public AdminProductLister(String adminListUrl) {
        this.adminListUrl = adminListUrl;
    }

    /** Collects ONLY the “Zobrazit” links from all pages. */
    public List<String> getAllProductViewLinks(WpAuthSession session, Integer maxPages) throws IOException {
        List<String> out = new ArrayList<>();
        int page = 1;
        int hardMax = (maxPages != null && maxPages > 0) ? maxPages : Integer.MAX_VALUE;

        while (page <= hardMax) {
            String url = page == 1 ? adminListUrl : adminListUrl + (adminListUrl.contains("?") ? "&" : "?") + "paged=" + page;
            Document doc = session.get(url);

            for (Element tr : doc.select("tr[id^=post-]")) {
                Element a = tr.selectFirst("span.view > a[href]");
                if (a != null) out.add(a.absUrl("href").isEmpty() ? a.attr("href") : a.absUrl("href"));
            }

            Element next = doc.selectFirst(".tablenav-pages a.next-page, .tablenav-pages a.next");
            if (next == null) {
                Element totalSpan = doc.selectFirst(".tablenav-pages .total-pages, .tablenav-pages .total");
                if (totalSpan != null) {
                    int total = parseIntSafe(totalSpan.text());
                    if (page >= total) break;
                } else {
                    break; // single page
                }
            }
            page++;
            try { Thread.sleep(200); } catch (InterruptedException ignored) {}
        }
        return out;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("\\D+","")); } catch (Exception e) { return 1; }
    }
}