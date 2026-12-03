package vn.rikkei.helpdesk.ai;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiController {
    private final TriageService service;

    public AiController(TriageService service) {
        this.service = service;
    }

    @PostMapping("/api/ai/triage")
    public TriageResponse triage(@Valid @RequestBody TriageRequest request) {
        return service.triage(request);
    }
}
