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
import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;
import cz.antik.newsletter.service.artregional.ARMotiveService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/motives")
@RequiredArgsConstructor
public class ARMotiveController extends BaseController {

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
}