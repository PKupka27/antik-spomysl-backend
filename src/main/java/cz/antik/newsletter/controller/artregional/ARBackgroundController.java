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

import cz.antik.newsletter.model.artregional.ARBackgroundFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARBackgroundDTO;
import cz.antik.newsletter.service.artregional.ARBackgroundService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/backgrounds")
@RequiredArgsConstructor
public class ARBackgroundController {

    private final ARBackgroundService arBackgroundService;

    @GetMapping
    public List<ARBackgroundDTO> getALlBackgrounds() {
        return arBackgroundService.getAllBackgrounds();
    }

    @PostMapping
    public ARBackgroundDTO createBackground(@RequestBody ARBackgroundDTO backgroundDTO) {
        return arBackgroundService.createBackground(backgroundDTO);
    }

    @DeleteMapping("/{id}")
    public void deleteBackground(@PathVariable String id) {
        this.arBackgroundService.deleteBackgroundById(id);
    }

    @PutMapping("/{id}")
    public ARBackgroundDTO editBackground(@PathVariable String id, @RequestBody ARBackgroundDTO backgroundDTO) {
        return this.arBackgroundService.editBackground(id, backgroundDTO);
    }

    @PostMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterBackgrounds(
        @RequestBody ARBackgroundFilterInput filter,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Sort sort = buildSort(filter);

        Page<ARBackgroundDTO> result = arBackgroundService.search(filter, pageable, sort);

        Map<String, Object> response = new HashMap<>();
        response.put("backgrounds", result.getContent());
        response.put("currentPage", result.getNumber());
        response.put("totalItems", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());

        return ResponseEntity.ok(response);
    }

    private Sort buildSort(ARBackgroundFilterInput filter) {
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
