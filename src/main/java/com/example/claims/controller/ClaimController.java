package com.example.claims.controller;

import java.util.Set;

import com.example.claims.model.AgentResult;
import com.example.claims.model.DocumentType;
import com.example.claims.service.ClaimsAgent;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ClaimController {

    private final ClaimsAgent agent;

    public ClaimController(ClaimsAgent agent) {
        this.agent = agent;
    }

    public record ClaimRequest(String text, Set<DocumentType> documents) {
    }

    @PostMapping("/claims")
    public AgentResult submit(@RequestBody ClaimRequest request) {
        if (request.text() == null || request.text().isBlank() || request.text().length() > 5000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "text must be 1 to 5000 characters");
        }
        return agent.handle(request.text(), request.documents() == null ? Set.of() : request.documents());
    }
}
