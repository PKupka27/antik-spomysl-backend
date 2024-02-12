package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import cz.antik.newsletter.model.CurrencyRatesDAO;
import cz.antik.newsletter.repository.CategoryRepository;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.SubscriberRepository;

@Service
public class SampleDataService {

    ProductRepository productRepository;

    CategoryRepository categoryRepository;

    CurrencyRatesRepository currencyRatesRepository;

    SubscriberRepository subscriberRepository;

    RestTemplate restTemplate;

    private ModelMapper modelMapper;

    public SampleDataService(ProductRepository productRepository, CategoryRepository categoryRepository, CurrencyRatesRepository currencyRatesRepository,
                             SubscriberRepository subscriberRepository, RestTemplate restTemplate, ModelMapper modelMapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRatesRepository = currencyRatesRepository;
        this.subscriberRepository = subscriberRepository;
        this.restTemplate = restTemplate;
        this.modelMapper = modelMapper;
    }

    public void createCurrency() {
        CurrencyRatesDAO currencyRatesDAO = new CurrencyRatesDAO();
        currencyRatesDAO.setCurrencyName("CZK_EUR");
        currencyRatesDAO.setValue(24.0);
        currencyRatesRepository.save(currencyRatesDAO);
    }
}
