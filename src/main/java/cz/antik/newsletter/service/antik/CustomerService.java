package cz.antik.newsletter.service.antik;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import cz.antik.newsletter.model.antik.CustomerDTO;
import cz.antik.newsletter.model.payload.request.CustomerFilterRequest;

public interface CustomerService {
    List<CustomerDTO> saveAllCustomers(List<CustomerDTO> customers);
    List<CustomerDTO> getCustomers();
    CustomerDTO createCustomer(CustomerDTO customerDTO);
    CustomerDTO updateCustomer(String id, CustomerDTO customerDTO);
    void deleteCustomer(String id);
    Page<CustomerDTO> search(CustomerFilterRequest filter, Pageable pageable, Sort sort);

    List<CustomerDTO> searchByEmailOrSurname(String query);
}