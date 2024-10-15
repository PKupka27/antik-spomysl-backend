package cz.antik.newsletter.controller.artregional;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.service.artregional.ARMotiveService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/motives")
@RequiredArgsConstructor
public class ARMotiveController {

    private final ARMotiveService arMotiveService;
}
