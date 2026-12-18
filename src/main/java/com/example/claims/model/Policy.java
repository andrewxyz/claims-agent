package com.example.claims.model;

import java.time.LocalDate;

public record Policy(String number, String holder, String product, LocalDate start, LocalDate end) {

    public boolean covers(LocalDate date) {
        return !date.isBefore(start) && !date.isAfter(end);
    }
}
