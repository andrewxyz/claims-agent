package com.example.claims.model;

import java.util.List;

/**
 * status is null when the agent stopped without handing the claim over.
 * unverifiedSummary and draftMessage are written by the model, so a person must check them against the facts.
 */
public record AgentResult(ReviewStatus status, ClaimFacts facts, String unverifiedSummary, String draftMessage,
        List<Step> trace, double seconds) {

    public record Step(int number, String tool, String arguments, String result, double modelSeconds) {
    }
}
