package com.example.claims.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import com.example.claims.model.DocumentType;
import com.example.claims.model.PolicyStatus;
import com.example.claims.repository.PolicyRepository;

import org.junit.jupiter.api.Test;

class ClaimToolsTests {

    private static ClaimTools tools(String claim, DocumentType... uploaded) {
        return new ClaimTools(new PolicyRepository(), claim, Set.of(uploaded));
    }

    @Test
    void checksPolicyDates() {
        assertThat(tools("on 12 December\n 2026").checkPolicy(" mv-20391 ", "12 December 2026")).startsWith("ACTIVE");
        assertThat(tools("on 30 Sep 2026").checkPolicy("MV-30817", "30 Sep 2026")).startsWith("ACTIVE");
        assertThat(tools("on 1 October 2026").checkPolicy("MV-30817", "1 October 2026")).startsWith("NOT_ACTIVE");
        assertThat(tools("on 1 December 2026").checkPolicy("MV-99999", "1 December 2026")).startsWith("NOT_FOUND");
    }

    @Test
    void dateMustBeQuotedFromTheClaim() {
        ClaimTools tools = tools("on 1 December 2026");
        assertThat(tools.checkPolicy("MV-20391", "2026-01-01")).startsWith("ERROR");
        assertThat(tools.checkPolicy("MV-20391", "1 January 2026")).startsWith("ERROR");
        assertThat(tools.checkPolicy("MV-20391", null)).startsWith("ERROR");
        tools.checkPolicy("MV-20391", "1 December 2026");
        assertThat(tools.getIncidentDate()).isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    void readsOnlyFullUnambiguousDates() {
        LocalDate expected = LocalDate.of(2026, 12, 1);
        for (String s : List.of("1 December 2026", "1st of December 2026", "Dec 1, 2026", "1 Desember 2026",
                "2026-12-01", "Tuesday, 1 Dec 2026")) {
            assertThat(DateReader.read(s)).as(s).contains(expected);
        }
        for (String s : List.of("last Tuesday", "1 December", "05/12/2026", "31 February 2026",
                "1 December 2026 or 2 December 2026")) {
            assertThat(DateReader.read(s)).as(s).isEmpty();
        }
    }

    @Test
    void unclearDateGoesToAPerson() {
        ClaimTools tools = tools("hit last Tuesday");
        assertThat(tools.checkPolicy("MV-20391", "last Tuesday")).startsWith("DATE_UNCLEAR");
        assertThat(tools.submitForReview("POLICY_PROBLEM", "x")).contains("must be DATE_UNCLEAR");
        tools.draftMessage("Dear customer, on which date did this happen?");
        assertThat(tools.submitForReview("DATE_UNCLEAR", "x")).isEqualTo("SUBMITTED");
        assertThat(tools.getPolicyNumber()).isEqualTo("MV-20391");
        assertThat(tools.getPolicyStatus()).isEqualTo(PolicyStatus.UNKNOWN_DATE_UNCLEAR);
        assertThat(tools.getIncidentDate()).isNull();
        assertThat(tools.getClaimType()).isNull();
        assertThat(tools.getUploaded()).isEmpty();
        assertThat(tools.getMissingDocuments()).isNull();
    }

    @Test
    void comparesUploadsWithRequiredDocuments() {
        ClaimTools tools = tools("photos and police report attached", DocumentType.PHOTOS);
        assertThat(tools.checkDocuments("collision")).isEqualTo("MISSING: police report. Received: photos");
        assertThat(tools.checkDocuments("WINDSCREEN")).isEqualTo("COMPLETE. Received: photos");
        assertThat(tools.checkDocuments("THEFT"))
                .isEqualTo("MISSING: police report, vehicle registration. Received: photos");
        assertThat(tools("").checkDocuments("WINDSCREEN")).isEqualTo("MISSING: photos. Received: nothing");
        assertThat(tools.checkDocuments("FLOOD")).startsWith("ERROR");
    }

    @Test
    void cannotSubmitWithoutChecks() {
        ClaimTools tools = tools("on 12 December 2026", DocumentType.PHOTOS, DocumentType.POLICE_REPORT);
        assertThat(tools.submitForReview("READY_FOR_OFFICER", "x")).contains("checkPolicy");
        tools.checkPolicy("MV-20391", "12 December 2026");
        assertThat(tools.submitForReview("READY_FOR_OFFICER", "x")).contains("checkDocuments");
        assertThat(tools.submitForReview("APPROVED", "x")).startsWith("ERROR");
        assertThat(tools.review()).isEmpty();
        tools.checkDocuments("COLLISION");
        assertThat(tools.submitForReview("READY_FOR_OFFICER", "x")).isEqualTo("SUBMITTED");
        assertThat(tools.review()).isPresent();
    }

    @Test
    void rejectsAStatusThatContradictsTheChecks() {
        ClaimTools tools = tools("on 5 December 2026", DocumentType.PHOTOS);
        tools.checkPolicy("MV-20391", "5 December 2026");
        tools.checkDocuments("COLLISION");
        assertThat(tools.submitForReview("READY_FOR_OFFICER", "x")).contains("must be WAITING_FOR_DOCUMENTS");
        assertThat(tools.submitForReview("POLICY_PROBLEM", "x")).startsWith("ERROR");
        assertThat(tools.submitForReview("WAITING_FOR_DOCUMENTS", "x")).contains("draftMessage first");
        tools.draftMessage("Dear customer, please send the police report.");
        assertThat(tools.submitForReview("WAITING_FOR_DOCUMENTS", "x")).isEqualTo("SUBMITTED");
        assertThat(tools.getPolicyNumber()).isEqualTo("MV-20391");
        assertThat(tools.getPolicyStatus()).isEqualTo(PolicyStatus.ACTIVE);
        assertThat(tools.getIncidentDate()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(tools.getClaimType()).isEqualTo("COLLISION");
        assertThat(tools.getUploaded()).containsExactly(DocumentType.PHOTOS);
        assertThat(tools.getMissingDocuments()).containsExactly(DocumentType.POLICE_REPORT);
    }

    @Test
    void cannotDraftBeforeThePolicyCheck() {
        assertThat(tools("x").draftMessage("hi")).contains("checkPolicy first");
    }
}
