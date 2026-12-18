package com.example.claims.model;

/** The result of checkPolicy, set by Java from the policy dates. */
public enum PolicyStatus {
    ACTIVE, NOT_ACTIVE_ON_INCIDENT_DATE, NOT_FOUND, UNKNOWN_DATE_UNCLEAR
}
