package com.example.claims.repository;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.example.claims.model.Policy;

import org.springframework.stereotype.Repository;

/** Made-up policies. Replace with a real database later. */
@Repository
public class PolicyRepository {

    private final Map<String, Policy> policies = Map.of(
            "MV-20391", new Policy("MV-20391", "Test Customer A", "Motor Comprehensive",
                    LocalDate.of(2026, 3, 1), LocalDate.of(2027, 2, 28)),
            "MV-10022", new Policy("MV-10022", "Test Customer B", "Motor Comprehensive",
                    LocalDate.of(2026, 6, 15), LocalDate.of(2027, 6, 14)),
            "MV-30817", new Policy("MV-30817", "Test Customer C", "Motor Comprehensive",
                    LocalDate.of(2025, 10, 1), LocalDate.of(2026, 9, 30)));

    public Optional<Policy> find(String number) {
        return number == null ? Optional.empty()
                : Optional.ofNullable(policies.get(number.trim().toUpperCase(Locale.ROOT)));
    }
}
