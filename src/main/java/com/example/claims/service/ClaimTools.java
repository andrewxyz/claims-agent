package com.example.claims.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.claims.model.DocumentType;
import com.example.claims.model.Policy;
import com.example.claims.model.PolicyStatus;
import com.example.claims.model.ReviewStatus;
import com.example.claims.repository.PolicyRepository;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * The only things the agent can do. One instance is created per claim, so it also holds that claim's results.
 * Facts and rules live here in normal code; the model only decides which tool to call next.
 */
public class ClaimTools {

    private static final Map<String, List<DocumentType>> REQUIRED_DOCUMENTS = Map.of(
            "COLLISION", List.of(DocumentType.PHOTOS, DocumentType.POLICE_REPORT),
            "THEFT", List.of(DocumentType.POLICE_REPORT, DocumentType.VEHICLE_REGISTRATION),
            "WINDSCREEN", List.of(DocumentType.PHOTOS));

    private final PolicyRepository policies;
    private final String claimText;
    private final Set<DocumentType> uploaded;
    private LocalDate incidentDate;
    private String policyNumber;
    private PolicyStatus policyStatus; // null until checked
    private String claimType;
    private List<DocumentType> missingDocuments; // null until checked
    private String draft;
    private Review review;

    public ClaimTools(PolicyRepository policies, String claimText, Set<DocumentType> uploaded) {
        this.policies = policies;
        this.claimText = normalize(claimText);
        this.uploaded = Set.copyOf(uploaded);
    }

    private static String normalize(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }

    @Tool(description = "Look up a policy and check whether it was active on the incident date.")
    public String checkPolicy(
            @ToolParam(description = "Policy number exactly as written in the claim, e.g. MV-12345") String policyNumber,
            @ToolParam(description = "The customer's own words for the incident date, copied exactly from the claim including the year if given. Do not convert or complete it.") String incidentDateQuote) {
        String quote = normalize(incidentDateQuote);
        if (quote.isEmpty() || !claimText.contains(quote)) {
            return "ERROR: incidentDateQuote must be copied word for word from the claim";
        }
        this.policyNumber = policyNumber;
        incidentDate = DateReader.read(quote).orElse(null);
        Optional<Policy> found = policies.find(policyNumber);
        if (found.isEmpty()) {
            policyStatus = PolicyStatus.NOT_FOUND;
            return "NOT_FOUND: no policy with number " + policyNumber;
        }
        // The date is converted here, not by the model, which can get it wrong.
        if (incidentDate == null) {
            policyStatus = PolicyStatus.UNKNOWN_DATE_UNCLEAR;
            return "DATE_UNCLEAR: policy exists, but the claim gives no full date. Ask the customer for the day, month and year.";
        }
        Policy p = found.get();
        policyStatus = p.covers(incidentDate) ? PolicyStatus.ACTIVE : PolicyStatus.NOT_ACTIVE_ON_INCIDENT_DATE;
        return "%s: %s, valid %s to %s, incident date %s".formatted(
                policyStatus, p.product(), p.start(), p.end(), incidentDate);
    }

    @Tool(description = "Compare the files the customer really uploaded with the documents this type of claim needs.")
    public String checkDocuments(
            @ToolParam(description = "One of: COLLISION, THEFT, WINDSCREEN") String claimType) {
        List<DocumentType> required = claimType == null ? null
                : REQUIRED_DOCUMENTS.get(claimType.trim().toUpperCase(Locale.ROOT));
        if (required == null) {
            return "ERROR: claimType must be COLLISION, THEFT or WINDSCREEN";
        }
        this.claimType = claimType.trim().toUpperCase(Locale.ROOT);
        missingDocuments = required.stream().filter(d -> !uploaded.contains(d)).toList();
        return "%s. Received: %s".formatted(
                missingDocuments.isEmpty() ? "COMPLETE" : "MISSING: " + labels(missingDocuments), labels(uploaded));
    }

    private static String labels(Collection<DocumentType> documents) {
        return documents.isEmpty() ? "nothing"
                : documents.stream().sorted().map(DocumentType::label).collect(Collectors.joining(", "));
    }

    @Tool(description = "Draft a short message addressed to the customer ('Dear customer, ... you ...') that says what they need to send or clarify. It is saved for the officer to check and never sent automatically.")
    public String draftMessage(@ToolParam(description = "The message text") String text) {
        if (text == null || text.isBlank()) {
            return "ERROR: text is empty";
        }
        if (policyStatus == null) {
            return "ERROR: call checkPolicy first";
        }
        draft = text.trim();
        return "DRAFT_SAVED";
    }

    @Tool(description = "Finish by handing the claim to a human claims officer. Call this last.")
    public String submitForReview(
            @ToolParam(description = "READY_FOR_OFFICER, WAITING_FOR_DOCUMENTS, POLICY_PROBLEM or DATE_UNCLEAR") String status,
            @ToolParam(description = "Two-sentence factual summary for the officer") String summary) {
        if (policyStatus == null) {
            return "ERROR: call checkPolicy first";
        }
        ReviewStatus parsed;
        try {
            parsed = ReviewStatus.valueOf(status == null ? "" : status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return "ERROR: status must be READY_FOR_OFFICER, WAITING_FOR_DOCUMENTS, POLICY_PROBLEM or DATE_UNCLEAR";
        }
        if (policyStatus == PolicyStatus.ACTIVE && missingDocuments == null) {
            return "ERROR: call checkDocuments first";
        }
        // The checks decide the status, not the model: a customer cannot talk it into a different one.
        ReviewStatus allowed = switch (policyStatus) {
            case NOT_FOUND, NOT_ACTIVE_ON_INCIDENT_DATE -> ReviewStatus.POLICY_PROBLEM;
            case UNKNOWN_DATE_UNCLEAR -> ReviewStatus.DATE_UNCLEAR;
            case ACTIVE -> missingDocuments.isEmpty() ? ReviewStatus.READY_FOR_OFFICER
                    : ReviewStatus.WAITING_FOR_DOCUMENTS;
        };
        if (parsed != allowed) {
            return "ERROR: the checks do not support %s, the status must be %s".formatted(parsed, allowed);
        }
        if (parsed != ReviewStatus.READY_FOR_OFFICER && draft == null) {
            return "ERROR: the customer must be told about this, call draftMessage first";
        }
        review = new Review(parsed, summary);
        return "SUBMITTED";
    }

    String getPolicyNumber() {
        return policyNumber;
    }

    PolicyStatus getPolicyStatus() {
        return policyStatus;
    }

    LocalDate getIncidentDate() {
        return incidentDate;
    }

    String getClaimType() {
        return claimType;
    }

    Set<DocumentType> getUploaded() {
        return uploaded;
    }

    List<DocumentType> getMissingDocuments() {
        return missingDocuments;
    }

    Optional<Review> review() {
        return Optional.ofNullable(review);
    }

    Optional<String> draft() {
        return Optional.ofNullable(draft);
    }
}
