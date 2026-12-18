package com.example.claims.model;

/** What the claims officer needs to do next. There is deliberately no APPROVED or REJECTED. */
public enum ReviewStatus {
    READY_FOR_OFFICER, WAITING_FOR_DOCUMENTS, POLICY_PROBLEM, DATE_UNCLEAR
}
