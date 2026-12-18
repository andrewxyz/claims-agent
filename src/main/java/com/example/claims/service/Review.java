package com.example.claims.service;

import com.example.claims.model.ReviewStatus;

/** What submitForReview accepted. Only used inside this package. */
record Review(ReviewStatus status, String summary) {
}
