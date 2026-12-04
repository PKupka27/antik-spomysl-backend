package cz.antik.newsletter.model.mappers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.antik.ImageAlt;

/**
 * imageAlts: API mapa url→alt ↔ seznam {url, alt} v DB.
 * URL obsahují tečky, které Spring Data MongoDB v klíčích mapy nepovolí.
 */
public final class ImageAltMapper {

    private ImageAltMapper() {
    }

    public static List<ImageAlt> toImageAltList(Map<String, String> alts) {
        if (alts == null) {
            return null;
        }
        List<ImageAlt> list = new ArrayList<>(alts.size());
        alts.forEach((url, alt) -> list.add(new ImageAlt(url, alt)));
        return list;
    }

    public static Map<String, String> toImageAltMap(List<ImageAlt> alts) {
        if (alts == null) {
            return null;
        }
        Map<String, String> map = new LinkedHashMap<>();
        for (ImageAlt a : alts) {
            if (a != null && a.getUrl() != null) {
                map.put(a.getUrl(), a.getAlt());
            }
        }
        return map;
    }
}
