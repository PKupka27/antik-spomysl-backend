package cz.antik.newsletter.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.CurrencyRatesDAO;

public interface CurrencyRatesRepository extends MongoRepository<CurrencyRatesDAO, String> {
    CurrencyRatesDAO findByCurrencyName(String name);
}
