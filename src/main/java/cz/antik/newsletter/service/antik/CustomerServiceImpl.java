package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.CustomerDAO;
import cz.antik.newsletter.model.antik.CustomerDTO;
import cz.antik.newsletter.model.mappers.CustomerMapper;
import cz.antik.newsletter.model.payload.request.CustomerFilterRequest;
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
            .toList();
        return customerRepository.saveAll(mappedCustomers).stream()
            .map(customerMapper::toDTO)
            .toList();
    }

    @Override
    public List<CustomerDTO> getCustomers() {
        return customerRepository.findAll().stream()
            .map(customerDAO -> customerMapper.toDTO(customerDAO))
            .toList();
    }

    @Override
    public CustomerDTO createCustomer(CustomerDTO customerDTO) {
        var customer = customerRepository.findByEmailIgnoreCase(customerDTO.email());
        if (customer.isPresent()) {
            logger.info("Customer already exists with id: %s", customerDTO.id());
            return customerDTO;
        } else {
            var result = customerRepository.save(customerMapper.toDAO(customerDTO));
            return customerMapper.toDTO(result);
        }
    }

    @Override
    public CustomerDTO updateCustomer(String id, CustomerDTO customerDTO) {
        CustomerDAO existing = customerRepository.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zákazník nenalezen: " + id));
        existing.setName(customerDTO.name());
        existing.setSurname(customerDTO.surname());
        existing.setEmail(customerDTO.email());
        existing.setPhone(customerDTO.phone());
        existing.setNote(customerDTO.note());
        return customerMapper.toDTO(customerRepository.save(existing));
    }

    @Override
    public void deleteCustomer(String id) {
        if (!customerRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Zákazník nenalezen: " + id);
        }
        customerRepository.deleteById(id);
    }

    @Override
    public Page<CustomerDTO> search(CustomerFilterRequest filter, Pageable pageable, Sort sort) {
        return customerRepository.search(filter, pageable, sort)
            .map(customerMapper::toDTO);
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
