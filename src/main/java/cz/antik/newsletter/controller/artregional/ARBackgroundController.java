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
import cz.antik.newsletter.model.artregional.dto.ARBackgroundDTO;
import cz.antik.newsletter.service.artregional.ARBackgroundService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/backgrounds")
@RequiredArgsConstructor
public class ARBackgroundController extends BaseController {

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
}