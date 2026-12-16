package cz.antik.newsletter.model.pofil.mappers;

import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.springframework.beans.factory.annotation.Autowired;

import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.service.pofil.PFLVatCalculator;

/**
 * MapStruct mapper for PFL orders.
 *
 * <p>The {@link #fillVatItemsFallback} method runs after each {@code toDTO} call and
 * back-computes the vatItems* fields for legacy orders that pre-date the Part B change
 * (where {@code vatItemsGross} is null in the DB document). New orders have the fields
 * set by the service and the fallback is skipped.
 */
@Mapper(componentModel = "spring")
public abstract class PFLOrderMapper {

    /** Injected by Spring into the MapStruct-generated subclass. */
    @Autowired
    protected AppPofilProperties appPofilProperties;

    public abstract PFLOrderDTO toDTO(PFLOrderDAO dao);

    public abstract PFLOrderDAO toDAO(PFLOrderDTO dto);

    public abstract PFLOrderItemDTO toItemDTO(PFLOrderItemDAO dao);

    public abstract PFLOrderItemDAO toItemDAO(PFLOrderItemDTO dto);

    /**
     * Fallback: if {@code vatItemsGross} was not stored in the DB (legacy order),
     * compute it from the items snapshot + frozen exchange rate.
     * Never writes to the DB — DTO only.
     */
    @AfterMapping
    protected void fillVatItemsFallback(@MappingTarget PFLOrderDTO dto, PFLOrderDAO dao) {
        if (dto.getVatItemsGross() != null) {
            return; // already set by the service for new orders
        }
        if ("CZK".equalsIgnoreCase(dao.getCurrency())) {
            return; // CZK objednávky mají vatItems* vždy uložené (PFLVatCalculator.computeCzk)
        }
        double rate = appPofilProperties != null ? appPofilProperties.vatRate() : 0.21;
        double exchangeRate = dao.getExchangeRateEurCzk() != null ? dao.getExchangeRateEurCzk() : 0.0;
        PFLVatCalculator.Result r = PFLVatCalculator.compute(dao.getItems(), rate, exchangeRate);
        dto.setVatItemsRate(r.rate());
        dto.setVatItemsGross(r.grossEur());
        dto.setVatItemsVat(r.vatEur());
        dto.setVatItemsBase(r.baseEur());
        dto.setVatItemsGrossCzk(r.grossCzk());
        dto.setVatItemsVatCzk(r.vatCzk());
        dto.setVatItemsBaseCzk(r.baseCzk());
    }
}
