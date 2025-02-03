package cz.antik.newsletter.controller.artregional;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;
import cz.antik.newsletter.service.artregional.ARAuthorService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/authors")
@RequiredArgsConstructor
public class ARAuthorController extends BaseController {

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
}