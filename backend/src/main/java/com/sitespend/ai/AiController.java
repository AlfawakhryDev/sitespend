package com.sitespend.ai;

import com.sitespend.ai.AiDtos.AskRequest;
import com.sitespend.ai.AiDtos.AskResponse;
import com.sitespend.ai.AiDtos.Insights;
import com.sitespend.auth.AuthUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final SpendAssistant assistant;
    private final AiGateway gateway;

    public AiController(SpendAssistant assistant, AiGateway gateway) {
        this.assistant = assistant;
        this.gateway = gateway;
    }

    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request, @AuthenticationPrincipal AuthUser caller) {
        return new AskResponse(assistant.ask(request.question(), caller));
    }

    @GetMapping("/insights")
    public Insights insights(@RequestParam(defaultValue = "false") boolean refresh,
                             @AuthenticationPrincipal AuthUser caller) {
        return assistant.insights(caller, refresh);
    }

    @GetMapping("/status")
    public AiGateway.Status status(@AuthenticationPrincipal AuthUser caller) {
        return gateway.status(caller.companyId());
    }
}
