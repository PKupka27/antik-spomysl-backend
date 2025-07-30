package cz.antik.newsletter.controller.antik;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.antik.CustomerDTO;
import cz.antik.newsletter.service.antik.CustomerService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/customers")
@RequiredArgsConstructor
public class CustomerController extends BaseController {

    private final CustomerService customerService;

//    @GetMapping
//    public List<CustomerDTO> getCustomers() {
//        return customerService.getCustomers();
//    }

    @PostMapping
    public CustomerDTO createCusomer(@RequestBody CustomerDTO customerDTO) {
        return customerService.createCustomer(customerDTO);
    }

    @GetMapping
    public List<CustomerDTO> searchCustomers(@RequestParam String searchQuery) {
        return customerService.searchByEmailOrSurname(searchQuery);
    }

}