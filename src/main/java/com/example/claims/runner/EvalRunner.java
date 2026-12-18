package com.example.claims.runner;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.example.claims.model.AgentResult;
import com.example.claims.model.ClaimFacts;
import com.example.claims.model.DocumentType;
import com.example.claims.model.ReviewStatus;
import com.example.claims.service.ClaimsAgent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/** Scores the agent field by field on eval-claims.json. Start with the "eval" profile; writes eval-results.md. */
@Component
@Profile("eval")
public class EvalRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(EvalRunner.class);

    /** type and missing are null when they do not matter for the outcome, and are then not scored. */
    record EvalCase(String group, String name, String text, Set<DocumentType> uploaded, String policy, ReviewStatus status, LocalDate date,
            String type, Set<DocumentType> missing) {
    }

    private final ClaimsAgent agent;

    public EvalRunner(ClaimsAgent agent) {
        this.agent = agent;
    }

    @Override
    public void run(String... args) throws IOException {
        EvalCase[] cases;
        try (InputStream in = new ClassPathResource("eval-claims.json").getInputStream()) {
            cases = JsonMapper.builder().build().readValue(in, EvalCase[].class);
        }
        Map<String, int[]> fields = new LinkedHashMap<>();
        Map<String, int[]> groups = new LinkedHashMap<>();
        List<String> rows = new ArrayList<>();
        double total = 0;
        for (int i = 0; i < cases.length; i++) {
            EvalCase c = cases[i];
            log.info("=== {}/{} {} ===", i + 1, cases.length, c.name());
            List<String> wrong = new ArrayList<>();
            double seconds = 0;
            try {
                AgentResult r = agent.handle(c.text(), c.uploaded());
                seconds = r.seconds();
                ClaimFacts f = r.facts();
                score(fields, wrong, "status", c.status(), r.status());
                score(fields, wrong, "date", c.date(), f.incidentDate());
                if (c.policy() != null) {
                    score(fields, wrong, "policy", c.policy(),
                            f.policyNumber() == null ? null : f.policyNumber().trim().toUpperCase(Locale.ROOT));
                }
                if (c.type() != null) {
                    score(fields, wrong, "type", c.type(), f.claimType());
                    score(fields, wrong, "missing", c.missing(),
                            f.missingDocuments() == null ? null : Set.copyOf(f.missingDocuments()));
                }
                log.info("facts: {} | draft: {}", f, r.draftMessage());
            } catch (RuntimeException e) {
                wrong.add("crashed: " + e.getMessage());
            }
            count(groups, c.group(), wrong.isEmpty());
            total += seconds;
            rows.add("| %d | %s | %s | %s | %.0f s | %s |".formatted(i + 1, c.group(), c.name(),
                    wrong.isEmpty() ? "PASS" : "**FAIL**", seconds, String.join("; ", wrong)));
            log.info(rows.getLast());
        }
        List<String> report = new ArrayList<>(List.of("# Claims agent evaluation", "",
                "Claims fully correct: %d of %d. Total time: %.0f s.".formatted(
                        groups.values().stream().mapToInt(v -> v[0]).sum(), cases.length, total),
                "", "| Scored by | Correct |", "|---|---|"));
        fields.forEach((k, v) -> report.add("| field: %s | %d / %d |".formatted(k, v[0], v[1])));
        groups.forEach((k, v) -> report.add("| group: %s | %d / %d |".formatted(k, v[0], v[1])));
        report.addAll(List.of("", "| # | Group | Claim | Result | Time | Mistakes |", "|---|---|---|---|---|---|"));
        report.addAll(rows);
        Files.write(Path.of("eval-results.md"), report);
        log.info("Wrote eval-results.md");
    }

    private static void score(Map<String, int[]> fields, List<String> wrong, String field, Object expected, Object got) {
        boolean ok = Objects.equals(expected, got);
        count(fields, field, ok);
        if (!ok) {
            wrong.add("%s: expected %s, got %s".formatted(field, expected, got));
        }
    }

    private static void count(Map<String, int[]> counts, String key, boolean ok) {
        int[] v = counts.computeIfAbsent(key, k -> new int[2]);
        v[0] += ok ? 1 : 0;
        v[1]++;
    }
}
