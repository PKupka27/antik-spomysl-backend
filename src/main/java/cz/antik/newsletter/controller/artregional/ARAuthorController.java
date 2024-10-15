package cz.antik.newsletter.controller.artregional;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.service.artregional.ARAuthorService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/authors")
@RequiredArgsConstructor
public class ARAuthorController {

    private final ARAuthorService authorService;
}
