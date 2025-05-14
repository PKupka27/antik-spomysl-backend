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
import cz.antik.newsletter.model.artregional.dto.ARTechniqueDTO;
import cz.antik.newsletter.service.artregional.ARTechniqueService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/techniques")
@RequiredArgsConstructor
public class ARTechniqueController extends BaseController {

    private final ARTechniqueService arTechniqueService;

    @GetMapping
    public List<ARTechniqueDTO> getAllTechniques() {
        return arTechniqueService.getAllTechniques();
    }

    @PostMapping
    public ARTechniqueDTO createTechnique(@RequestBody ARTechniqueDTO techniqueDTO) {
        return arTechniqueService.createTechnique(techniqueDTO);
    }

    @DeleteMapping("/{id}")
    public void deleteTechnique(@PathVariable String id) {
        this.arTechniqueService.deleteTechniqueById(id);
    }

    @PutMapping("/{id}")
    public ARTechniqueDTO editTechnique(@PathVariable String id, @RequestBody ARTechniqueDTO techniqueDTO) {
        return this.arTechniqueService.editTechnique(id, techniqueDTO);
    }
}