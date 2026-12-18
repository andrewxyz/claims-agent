package com.example.claims.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Facts recorded by the tools in normal code, not written by the model. Null means "not checked" or "unknown".
 * The policy number and claim type were still read from the claim by the model, so missingDocuments is only right
 * if the claim type is. uploadedDocuments comes from the upload form.
 */
public record ClaimFacts(String policyNumber, PolicyStatus policyStatus, LocalDate incidentDate, String claimType,
        Set<DocumentType> uploadedDocuments, List<DocumentType> missingDocuments) {

    public enum PolicyStatus {
        ACTIVE, NOT_ACTIVE_ON_INCIDENT_DATE, NOT_FOUND, UNKNOWN_DATE_UNCLEAR
    }
}
