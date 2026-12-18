package com.example.claims.model;

/** A policy clause found by PolicyClauseIndex: its number, its exact text from the policy wording, and how close it was. */
public record PolicyClause(String number, String text, double score) {
}
