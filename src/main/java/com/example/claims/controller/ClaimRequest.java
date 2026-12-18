package com.example.claims.controller;

import java.util.Set;

import com.example.claims.model.DocumentType;

/** The body of POST /claims. documents comes from the upload form, not from the customer's text. */
public record ClaimRequest(String text, Set<DocumentType> documents) {
}
