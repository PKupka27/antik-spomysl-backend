package cz.antik.newsletter.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.antik.CustomerDAO;
import cz.antik.newsletter.model.payload.request.CustomerFilterRequest;

public interface CustomerRepositoryCustom {
    Page<CustomerDAO> search(CustomerFilterRequest filter, Pageable pageable, Sort sort);
}
