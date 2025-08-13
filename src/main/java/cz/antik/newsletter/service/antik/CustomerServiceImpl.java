package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.antik.CustomerDTO;
import cz.antik.newsletter.model.mappers.CustomerMapper;
import cz.antik.newsletter.repository.CustomerRepository;

import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private static final Logger logger = LoggerFactory.getLogger(CustomerServiceImpl.class);

    private final CustomerRepository customerRepository;

    private final CustomerMapper customerMapper;

    @Override
    public List<CustomerDTO> saveAllCustomers(List<CustomerDTO> customers) {
        var mappedCustomers = customers.stream()
            .map(customerDto -> customerMapper.toDAO(customerDto))
            .collect(Collectors.toList());
        return customerRepository.saveAll(mappedCustomers).stream()
            .map(customerMapper::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public List<CustomerDTO> getCustomers() {
        return customerRepository.findAll().stream()
            .map(customerDAO -> customerMapper.toDTO(customerDAO))
            .collect(Collectors.toList());
    }

    @Override
    public CustomerDTO createCustomer(CustomerDTO customerDTO) {
        var customer = customerRepository.findByEmailIgnoreCase(customerDTO.getEmail());
        if (customer.isPresent()) {
            logger.info("Customer already exists with id: %s", customerDTO.getId());
            return customerDTO;
        } else {
            var result = customerRepository.save(customerMapper.toDAO(customerDTO));
            return customerMapper.toDTO(result);
        }
    }

    @Override
    public List<CustomerDTO> searchByEmailOrSurname(String query) {
        String normalized = diacriticSensitiveRegex(query.toLowerCase());

        return customerRepository.findAll().stream()
            .filter(c -> diacriticSensitiveRegex(c.getEmail()).toLowerCase().contains(normalized)
                         || diacriticSensitiveRegex(c.getSurname()).toLowerCase().contains(normalized))
            .map(customerMapper::toDTO)
            .toList();
    }

}