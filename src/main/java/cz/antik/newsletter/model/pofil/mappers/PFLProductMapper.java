package cz.antik.newsletter.model.pofil.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;

@Mapper(componentModel = "spring")
public interface PFLProductMapper {

    // price / priceEur se nepřebírají z uložené hodnoty – dopočítá je PFLProductServiceImpl z priceCzk.
    @Mapping(target = "id", source = "pofilId")
    @Mapping(target = "price", ignore = true)
    @Mapping(target = "priceEur", ignore = true)
    @Mapping(target = "priceOriginal", ignore = true)
    @Mapping(target = "categoryName", ignore = true)
    @Mapping(target = "location", ignore = true)
    @Mapping(target = "currentBid", source = "auctionCurrentBid")
    @Mapping(target = "bidCount", source = "auctionBidCount")
    PFLProductDTO toDTO(PFLProductDAO dao);

    // priceCzk je jen pro čtení: z DTO od klienta se nikdy nepřebírá (plní ho migrace).
    @Mapping(target = "priceCzk", ignore = true)
    // location se z DTO klienta nepřebírá (edituje se jen přes /pofil/admin/products).
    @Mapping(target = "location", ignore = true)
    @Mapping(target = "auctionCurrentBid", source = "currentBid")
    @Mapping(target = "auctionBidCount", source = "bidCount")
    PFLProductDAO toDAO(PFLProductDTO dto);
}
