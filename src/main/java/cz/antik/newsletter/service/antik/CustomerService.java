package cz.antik.newsletter.service.antik;

import java.util.List;

import cz.antik.newsletter.model.antik.CustomerDTO;

public interface CustomerService {
    List<CustomerDTO> saveAllCustomers(List<CustomerDTO> customers);
    List<CustomerDTO> getCustomers();
    CustomerDTO createCustomer(CustomerDTO customerDTO);

    List<CustomerDTO> searchByEmailOrSurname(String query);
}