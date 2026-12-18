package com.example.claims.runner;

import java.time.LocalDate;
import java.util.Set;

import com.example.claims.model.DocumentType;
import com.example.claims.model.ReviewStatus;

/**
 * One claim from eval-claims.json, with the expected answers. type and missing are null when they do not matter for
 * the outcome, and are then not scored.
 */
record EvalCase(String group, String name, String text, Set<DocumentType> uploaded, String policy, ReviewStatus status,
        LocalDate date, String type, Set<DocumentType> missing) {
}
