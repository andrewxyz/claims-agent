# 5. RAG: how it works and how to continue

**State: not built yet.** This project doesn't use bge-m3 today. This folder has a made-up policy document and a
starter class that compiles but hasn't been run.

## Goal

The officer should see the policy clause that matters for a claim, such as "2.1 Flood: not covered unless...", without
searching for it.

## How embeddings work

An embedding model turns text into a list of numbers that represents its meaning. bge-m3 gives 1,024 numbers per text.
Texts with similar meanings get similar numbers, even if the words differ:

```
"car damaged by high water"   -> [0.12, -0.40, ...]  \  close together
"flood damage"                -> [0.11, -0.38, ...]  /
"cracked windscreen"          -> [-0.52, 0.09, ...]     far away
```

(These numbers are only an illustration.)

**RAG** (retrieval-augmented generation) uses this to give a model the right text to read:

```
Once:            policy document -> split into clauses -> bge-m3 -> store numbers + text
Every question:  question -> bge-m3 -> find the closest clauses -> give their text to Qwen
```

| | bge-m3 | Vector store | Qwen |
|---|---|---|---|
| Job | Text to numbers | Finds the closest numbers | Reads the text and answers |

Use the same embedding model for documents and questions. If you change it, embed all the documents again.

## Try bge-m3 by itself

```powershell
ollama pull bge-m3
```

```powershell
$r = Invoke-RestMethod http://localhost:11434/api/embed -Method Post -ContentType "application/json" -Body '{"model":"bge-m3","input":"flood damage"}'
$r.embeddings[0].Count
```

It should print 1024.

## Plan

1. **Add the library** to `pom.xml`, next to the Ollama starter:
   ```xml
   <dependency>
       <groupId>org.springframework.ai</groupId>
       <artifactId>spring-ai-vector-store</artifactId>
   </dependency>
   ```
2. **Choose the embedding model** in `application.properties`:
   ```properties
   spring.ai.ollama.embedding.model=bge-m3
   ```
3. **Copy the starter files:** `rag-starter/policy-wording.md` to `src/main/resources/`,
   `rag-starter/PolicyClauseIndex.java` to `src/main/java/com/example/claims/repository/`, and
   `rag-starter/PolicyClause.java` to `src/main/java/com/example/claims/model/`.
4. **Test the search alone first,** without Qwen. Write about 15 questions with the clause each should find, in English
   and Indonesian, and count how often it is in the top 3. If search is wrong, the agent can't be right.
5. **Add a fifth tool** to `ClaimTools`, for example `findClauses(question)`, that returns the top 2 or 3 clauses.
   `ClaimTools` will need the `PolicyClauseIndex` passed in, like `PolicyRepository`.
6. **Keep the facts in Java:** the officer must never see a clause as Qwen remembers it, so take the clause numbers
   and exact text from the store:
   - In `findClauses`, save the clauses it returns in a field of `ClaimTools`, with a package-private getter such as
     `getClauses()`.
   - Add a `clauses` field to `ClaimFacts`.
   - In `ClaimsAgent.handle()`, pass `tools.getClauses()` where the `ClaimFacts` is created.

   Use the `model/PolicyClause` record for each clause. It's in `model` and not in `repository` because `ClaimFacts`
   uses it, and `model` must not depend on `repository`.
7. **Extend the tests:** add the expected clause to `eval-claims.json`, include a flood claim, and rerun all claims to
   check that nothing got worse.

## Design rules to keep

- The agent shows clauses. **A person decides** whether the claim is covered.
- If no clause fits well, say "no clause found" instead of showing a weak match. Choose the minimum score by testing.
- Keep tool results short. Every clause makes each later step slower: Qwen reads about 60 tokens per second here.

## Later

| Need | Option |
|---|---|
| Real PDF wording | `spring-ai-pdf-document-reader`; scanned PDFs need text recognition first |
| Data that survives a restart | `SimpleVectorStore` can save to a file; for real use, PostgreSQL with `spring-ai-starter-vector-store-pgvector` |
| Exact terms and clause numbers | Combine meaning search with keyword search |

**Memory:** Qwen uses about 16 GB and bge-m3 about 1.2 GB more. Close heavy apps first. If RAM runs short, Ollama may
unload one model to load the other, which makes every step slow.

## Prompt for a new session

Open the project folder in a new session and paste:

> This is a Spring Boot claims agent that uses a local Qwen model through Ollama. Read README.md, then
> docs/4-FINDINGS-AND-CHANGES.md and docs/5-RAG-NEXT-STEPS.md. Then build the RAG part by following the plan in
> docs/5-RAG-NEXT-STEPS.md. Start with steps 1 to 4, and show me the search results before connecting it to the agent.
> Keep the existing rules in ClaimTools, use only made-up data, and ask before downloading models.
