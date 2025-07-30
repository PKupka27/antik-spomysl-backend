package cz.antik.newsletter.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.service.OpenAiService;

@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController extends BaseController {

    private final OpenAiService openAiService;

    @PostMapping("/generate-description")
    public Mono<Map<String, String>> generateDescription(@RequestBody Map<String, String> request) {
        String imageUrl = request.get("imageUrl");
        String keywords = request.getOrDefault("keywords", "");
        String additionalQuery = request.getOrDefault("additionalQuery", "");
        return openAiService.generateDescription(imageUrl, keywords, additionalQuery);
    }
}