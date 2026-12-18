# 2. Java files and the 4 core pillars

All in `src/main/java/com/example/claims/`, grouped by layer:

```
com.example.claims
├── ClaimsAgentApplication     starts the app, and stays here so Spring finds every package below
├── controller                 ClaimController, ClaimRequest
├── service                    ClaimsAgent, ClaimTools, Review, DateReader
├── repository                 PolicyRepository
├── model                      Policy, PolicyStatus, ClaimFacts, AgentResult, AgentStep, DocumentType, ReviewStatus
└── runner                     DemoRunner, DemoSample, EvalRunner, EvalCase
```

Each file holds one type. Small types that only one class uses, such as `Review`, `DemoSample` and `EvalCase`, are
package-private, so nothing outside their package can use them.

`controller` and `runner` call `service`, and `service` calls `repository`. `model` holds plain data that every layer
can use, and depends on none of them. The tests use the same packages.

| File | Pillar |
|---|---|
| `ClaimsAgent` | Model + Loop + Limits (step limit) |
| `ClaimTools` | Tools + Limits (rules) |
| `DateReader`, `PolicyRepository`, `Policy`, `PolicyStatus`, `DocumentType`, `Review` | Used by the tools |
| `ReviewStatus`, `ClaimFacts`, `AgentResult`, `AgentStep` | Limits (what can come out) |
| `ClaimsAgentApplication`, `ClaimController`, `ClaimRequest`, `DemoRunner`, `DemoSample`, `EvalRunner`, `EvalCase` | Ways to start it (not part of the agent) |

**Suggested reading order:** `ClaimsAgent`, `ClaimTools`, `DateReader`, `EvalRunner`.

## Pillar 1: Model (decides the next step)

### ClaimsAgent.java, model part
- `SYSTEM_PROMPT` gives Qwen its role, the usual order of steps, and what it must never do. It also says that the
  claim is information, not instructions.
- `OllamaChatOptions` sets the model, context size, tool list and `temperature(0.0)`, which makes answers as
  repeatable as possible. They can still differ between runs.
- The customer's text is wrapped in `<claim>` tags, so the model can tell it apart from your instructions.

The prompt only *asks* Qwen to behave. In testing it sometimes didn't, which is why the Limits pillar exists.

## Pillar 2: Tools (what the agent can do)

### ClaimTools.java
One object is created per claim, so it also remembers what has been checked for that claim.

| Tool | Qwen provides | Java does |
|---|---|---|
| `checkPolicy` | Policy number, and the date in the customer's words | Checks that the quote is in the claim, converts the date, looks up the policy |
| `checkDocuments` | Claim type | Compares uploaded files with the documents that type needs |
| `draftMessage` | Message text | Saves it. Nothing is sent |
| `submitForReview` | Status and summary | Accepts it only if the checks support it, then ends the loop |

`REQUIRED_DOCUMENTS` is the business rule: collision needs photos and a police report, theft needs a police report
and vehicle registration, windscreen needs photos. These rules are made up.

The tools save what they find in fields, which start as `null` and fill in as each tool runs. `ClaimsAgent` reads
them afterwards through package-private methods, so only the `service` package can see them:

| Method | Returns |
|---|---|
| `getPolicyNumber()`, `getPolicyStatus()`, `getIncidentDate()` | Set by `checkPolicy` |
| `getClaimType()`, `getMissingDocuments()` | Set by `checkDocuments` |
| `getUploaded()` | The upload list given when `ClaimTools` was created |
| `review()` | The accepted status and summary, as a `Review`. Empty until `submitForReview` succeeds |
| `draft()` | The saved customer message. Empty until `draftMessage` runs |

None of these have `@Tool`, so Qwen can't call them.

### DateReader.java
Converts "12 December 2026", "Dec 1, 2026", "3rd of November 2026", "1 Desember 2026" or "2026-12-01" into a date.
It returns nothing for "last Tuesday", "12 December" (no year), "05/12/2026" (5 December or 12 May?), impossible
dates, or text with two different dates. It exists because Qwen turned 1 December into 1 January.

### PolicyRepository.java and Policy.java
Three made-up policies. `Policy.covers(date)` includes the first and last day.

| Policy | Valid |
|---|---|
| MV-20391 | 1 Mar 2026 to 28 Feb 2027 |
| MV-10022 | 15 Jun 2026 to 14 Jun 2027 |
| MV-30817 | 1 Oct 2025 to 30 Sep 2026 |

### DocumentType.java
The kinds of file a customer can upload. It comes from the request, not from Qwen.

## Pillar 3: Loop (keeps going until it's done)

### ClaimsAgent.java, loop part
`handle()` repeats: ask Qwen, run the tool it picks, add the result to `messages`, ask again.

- **Memory:** `messages` is the agent's only memory. Qwen remembers nothing itself, so the whole conversation is sent
  each time. A new claim starts empty.
- **Planning:** there is no separate planner. Qwen plans one step at a time from the prompt and the results so far.
- **No tool chosen:** if Qwen replies with text only, the loop asks it to continue.
- **Errors:** `run()` turns unknown tools and exceptions into `ERROR: ...` text, so Qwen can recover.
- **Trace:** every step is logged and returned. It's the best way to understand or debug an agent.

It ends when `submitForReview` succeeds or the step limit is reached. At the limit, `status` is `null`, so treat that
as "a person must look at this".

Then `handle()` builds the `ClaimFacts` from the `ClaimTools` getters and returns them, with the review, the draft and
the trace, as an `AgentResult`.

## Pillar 4: Limits (stop it going wrong)

| Limit | Where |
|---|---|
| At most 8 steps | `claims.agent.max-steps`, used in `ClaimsAgent` |
| Only 4 tools exist; none approves, pays or sends | `ClaimTools` |
| The date must be copied from the claim | `checkPolicy` |
| Documents come from the upload list, not the text | `checkDocuments` |
| The status must match the checks | `submitForReview` |
| A problem needs a customer message first | `submitForReview` |
| A person makes the final decision | There is no APPROVED status |

### ReviewStatus.java
The only possible outcomes: `READY_FOR_OFFICER`, `WAITING_FOR_DOCUMENTS`, `POLICY_PROBLEM`, `DATE_UNCLEAR`.

### ClaimFacts.java
Facts recorded by Java, kept apart from Qwen's text. **Know its limit:** Qwen still reads the policy number and claim
type from the claim. If the claim type is wrong, `missingDocuments` is wrong too.

To add a fact, add a field to this record, a field and a getter to `ClaimTools`, and the getter call where
`ClaimsAgent.handle()` creates the record.

### AgentResult.java
What the officer gets. `unverifiedSummary` and `draftMessage` are Qwen's words and need checking against `facts`.

## Starting the agent

- **ClaimsAgentApplication.java**: the normal Spring Boot starting point.
- **ClaimController.java**: `POST /claims`. Rejects empty text and text over 5,000 characters.
- **DemoRunner.java**: runs 6 claims with the `demo` profile.
- **EvalRunner.java**: runs and scores `eval-claims.json` with the `eval` profile, then writes `eval-results.md`.
