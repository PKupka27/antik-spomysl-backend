package cz.antik.newsletter.controller.artregional;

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

import cz.antik.newsletter.model.artregional.ARAuthorFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;
import cz.antik.newsletter.service.artregional.ARAuthorService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/authors")
@RequiredArgsConstructor
public class ARAuthorController {

    private final ARAuthorService authorService;

    @GetMapping
    public List<ARAuthorDTO> getAllAuthors() {
        return authorService.getAllAuthors();
    }

    @PostMapping
    public ARAuthorDTO createCategory(@RequestBody ARAuthorDTO authorDTO) {
        return authorService.createAuthor(authorDTO);
    }

    @DeleteMapping("/{id}")
    public void deleteAuthor(@PathVariable String id) {
        this.authorService.deleteAuthorById(id);
    }

    @PutMapping("/{id}")
    public ARAuthorDTO editAuthor(@PathVariable String id, @RequestBody ARAuthorDTO authorDTO) {
        return this.authorService.editAuthor(id, authorDTO);
    }

    @PostMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterAuthors(
        @RequestBody ARAuthorFilterInput filter,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "12") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Sort sort = buildSort(filter);

        Page<ARAuthorDTO> result = authorService.search(filter, pageable, sort);

        return ResponseEntity.ok(buildPagedResponse(result));
    }

    private Sort buildSort(ARAuthorFilterInput filter) {
        if (filter.getSortFields() == null || filter.getSortFields().isEmpty()) {
            return Sort.by(Sort.Order.asc("surname")); // default sort for authors
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (int i = 0; i < filter.getSortFields().size(); i++) {
            String field = filter.getSortFields().get(i);
            String dir = (filter.getSortDirections() != null && i < filter.getSortDirections().size())
                         ? filter.getSortDirections().get(i)
                         : "asc";
            orders.add("desc".equalsIgnoreCase(dir)
                       ? Sort.Order.desc(field)
                       : Sort.Order.asc(field));
        }
        return Sort.by(orders);
    }

    private Map<String, Object> buildPagedResponse(Page<ARAuthorDTO> result) {
        Map<String, Object> response = new HashMap<>();
        response.put("authors", result.getContent());
        response.put("currentPage", result.getNumber());
        response.put("totalItems", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());
        return response;
    }
}