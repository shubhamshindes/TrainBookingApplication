package com.example.IRCTC.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/bookings/assistant")
public class AssistantController {

    private static final Logger log = LoggerFactory.getLogger(AssistantController.class);

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/ask")
    public ResponseEntity<?> ask(@RequestBody AssistantRequest body,
                                 @RequestHeader("Authorization") String authorization) {
        String question = body == null ? null : body.question();
        if (question == null || question.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "question is required"));
        }
        if (question.length() > 2000) {
            return ResponseEntity.badRequest().body(Map.of("error", "question must be 2000 characters or fewer"));
        }
        try {
            List<AssistantTurn> history = body.history() == null ? List.of() : body.history();
            return ResponseEntity.ok(assistantService.ask(question.strip(), authorization, history));
        } catch (RuntimeException e) {
            log.error("Assistant request failed", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Assistant is temporarily unavailable"));
        }
    }
}
