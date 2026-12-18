package com.example.claims.runner;

import java.time.LocalDate;
import java.util.Set;

import com.example.claims.model.DocumentType;
import com.example.claims.model.ReviewStatus;

/** A made-up claim for DemoRunner, with the expected outcome. */
record DemoSample(String name, String text, ReviewStatus expected, LocalDate date, Set<DocumentType> uploaded) {
}
