package cz.antik.newsletter.controller.antik;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.antik.CustomerDTO;
import cz.antik.newsletter.model.payload.request.CustomerFilterRequest;
import cz.antik.newsletter.service.antik.CustomerService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping
    public List<CustomerDTO> getCustomers() {
        return customerService.getCustomers();
    }

    @PostMapping
    public CustomerDTO createCustomer(@RequestBody CustomerDTO customerDTO) {
        return customerService.createCustomer(customerDTO);
    }

    @PutMapping("/{id}")
    public CustomerDTO updateCustomer(@PathVariable String id, @RequestBody CustomerDTO customerDTO) {
        return customerService.updateCustomer(id, customerDTO);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable String id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterCustomers(
        @RequestBody CustomerFilterRequest filter,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Sort sort = buildSort(filter);
        Page<CustomerDTO> result = customerService.search(filter, pageable, sort);
        return ResponseEntity.ok(buildPagedResponse(result));
    }

    @GetMapping("/search")
    public List<CustomerDTO> searchCustomers(@RequestParam String searchQuery) {
        return customerService.searchByEmailOrSurname(searchQuery);
    }

    private Sort buildSort(CustomerFilterRequest filter) {
        if (filter.getSortFields() == null || filter.getSortFields().isEmpty()) {
            return Sort.by(Sort.Direction.ASC, "surname");
        }
        List<Sort.Order> orders = new ArrayList<>();
        List<String> fields = filter.getSortFields();
        List<String> directions = filter.getSortDirections();
        for (int i = 0; i < fields.size(); i++) {
            Sort.Direction dir = (directions != null && i < directions.size()
                && "desc".equalsIgnoreCase(directions.get(i)))
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
            orders.add(new Sort.Order(dir, fields.get(i)));
        }
        return Sort.by(orders);
    }

    private Map<String, Object> buildPagedResponse(Page<CustomerDTO> result) {
        Map<String, Object> response = new HashMap<>();
        response.put("customers", result.getContent());
        response.put("currentPage", result.getNumber());
        response.put("totalItems", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());
        return response;
    }
}
