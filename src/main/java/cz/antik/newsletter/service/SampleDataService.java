package cz.antik.newsletter.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.modelmapper.ModelMapper;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.model.CurrencyRatesDAO;
import cz.antik.newsletter.model.Dimension;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.ProductStatus;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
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
