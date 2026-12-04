package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.ProductDAO;

@Mapper(componentModel = "spring", uses = ImageAltMapper.class)
public interface ProductMapper {

    ProductDAO toDAO(Product product);

    @Mapping(target = "rentalPlacementId",
        expression = "java(ProductMapper.buildRentalPlacementId(src.getRentalSection(), src.getRentalPlacement(), src.getCustomId()))")
    Product toDTO(ProductDAO src);

     static String buildRentalPlacementId(String section, String placement, String customId) {
        String s = trim(section), p = trim(placement), c = trim(customId);
        if (s == null && p == null && c == null) return null;
        StringBuilder sb = new StringBuilder();
        if (s != null) sb.append(s);
        if (p != null) { if (sb.length() > 0) sb.append('-'); sb.append(p); }
        if (c != null) { if (sb.length() > 0) sb.append('-'); sb.append(c); }
        return sb.toString();
    }
    static String trim(String v){ if(v==null) return null; v=v.trim(); return v.isEmpty()?null:v; }
}