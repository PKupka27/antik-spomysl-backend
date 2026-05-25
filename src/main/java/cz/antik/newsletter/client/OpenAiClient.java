package cz.antik.newsletter.client;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import java.util.List;
import java.util.Map;

@HttpExchange
public interface OpenAiClient {

    @PostExchange
    ChatResponse chat(@RequestBody Map<String, Object> payload);

    record ChatResponse(List<Choice> choices) {
        public record Choice(Message message) {}
        public record Message(String role, String content) {}
    }
}
