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

import cz.antik.newsletter.model.artregional.ARMotiveFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;
import cz.antik.newsletter.service.artregional.ARMotiveService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/motives")
@RequiredArgsConstructor
public class ARMotiveController {

    private final ARMotiveService arMotiveService;

    @GetMapping
    public List<ARMotiveDTO> getAllMotives() {
        return arMotiveService.getAllMotives();
    }

    @PostMapping
    public ARMotiveDTO createMotive(@RequestBody ARMotiveDTO motiveDTO) {
        return arMotiveService.createMotive(motiveDTO);
    }

    @DeleteMapping("/{id}")
    public void deleteMotive(@PathVariable String id) {
        this.arMotiveService.deleteMotiveById(id);
    }

    @PutMapping("/{id}")
    public ARMotiveDTO editMotive(@PathVariable String id, @RequestBody ARMotiveDTO motiveDTO) {
        return this.arMotiveService.editMotive(id, motiveDTO);
    }

    @PostMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterMotives(
        @RequestBody ARMotiveFilterInput filter,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Sort sort = buildSort(filter);

        Page<ARMotiveDTO> result = arMotiveService.search(filter, pageable, sort);

        Map<String, Object> response = new HashMap<>();
        response.put("motives", result.getContent());
        response.put("currentPage", result.getNumber());
        response.put("totalItems", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());

        return ResponseEntity.ok(response);
    }

    private Sort buildSort(ARMotiveFilterInput filter) {
        if (filter.getSortFields() == null || filter.getSortFields().isEmpty()) {
            return Sort.by(Sort.Order.asc("title"));
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (int i = 0; i < filter.getSortFields().size(); i++) {
            String field = filter.getSortFields().get(i);
            String dir = (filter.getSortDirections() != null && i < filter.getSortDirections().size())
                         ? filter.getSortDirections().get(i) : "asc";
            orders.add("desc".equalsIgnoreCase(dir) ? Sort.Order.desc(field) : Sort.Order.asc(field));
        }
        return Sort.by(orders);
    }
}
