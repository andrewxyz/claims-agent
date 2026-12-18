# Claims Agent

A small **agentic AI** project in Java. It reads a motor insurance claim written by a customer, checks it with
tools, drafts a message if something is missing, and hands it to a human claims officer.

It runs fully on your own computer: Spring Boot + Spring AI + Ollama + a local Qwen model. All data is made up.

**Main idea: the model reads and writes, normal Java code decides and enforces.**

## Status

| Part | State |
|---|---|
| Agent loop, 4 tools, rules, trace log | Working |
| REST API (`POST /claims`) | Working |
| Demo (6 claims) and evaluation (36 claims) | Working, 36 / 36 in the last run |
| Postman collection (11 requests) | Working, all checks passed in the last run |
| RAG: policy clause search with bge-m3 | **Not built yet.** Plan and starter code in [docs/5-RAG-NEXT-STEPS.md](docs/5-RAG-NEXT-STEPS.md) |

## Guides

1. [Build it step by step](docs/1-BUILD-STEP-BY-STEP.md): tools used and how the app was made
2. [Java files and the 4 core pillars](docs/2-JAVA-FILES.md): what every class does
3. [Testing](docs/3-TESTING.md): how to test, and all the claims that were tried
4. [Findings and changes](docs/4-FINDINGS-AND-CHANGES.md): what went wrong and what was fixed
5. [RAG next steps](docs/5-RAG-NEXT-STEPS.md): how embeddings work, and how to continue in a new session

## Architecture

```
 Customer text + list of uploaded files
                 |
                 v
 ClaimController / DemoRunner / EvalRunner      (3 ways to start the agent)
                 |
                 v
 +--------------- ClaimsAgent: the loop (max 8 steps) ----------------+
 |                                                                    |
 |   1. send conversation + tool list  ------>  Qwen (in Ollama)      |
 |   2. Qwen answers: "call tool X with Y"  <------                   |
 |   3. Java runs tool X                                              |
 |   4. the result is added to the conversation, go back to 1         |
 |                                                                    |
 +--------------------------------+-----------------------------------+
                                  |
                                  v
 ClaimTools: the only things the agent can do
   checkPolicy      -> PolicyRepository, DateReader
   checkDocuments   -> uploaded files compared with required documents
   draftMessage     -> saved, never sent
   submitForReview  -> accepted only if the checks support the status
                                  |
                                  v
 AgentResult for a human officer
   status, facts (recorded by Java), unverifiedSummary and draftMessage (written by Qwen), trace
```

The agent can never approve, reject or pay a claim: no tool or status exists for that.

### The 4 core pillars

| Pillar | Question it answers | In this project |
|---|---|---|
| **Model** | Who decides the next step? | Qwen, called through Spring AI's `ChatModel` |
| **Tools** | What can it do? | The 4 `@Tool` methods in `ClaimTools` |
| **Loop** | How does it keep going? | The `for` loop in `ClaimsAgent`, with the conversation as its memory |
| **Limits** | What stops it going wrong? | Step limit, rules in `ClaimTools`, human review |

Other books and courses may name the pillars differently (for example model, tools, memory, planning). Here, memory
and planning are both part of the loop.

## Run it

### You need

- Java 21 or newer. Maven is not needed: the included wrapper (`mvnw`) downloads it.
- [Ollama](https://ollama.com) running.
- About 15 GB of disk and 17 GB of free RAM for the model.

### 1. Create the model (once)

```powershell
ollama create qwen-code -f ollama/Modelfile
```

This downloads about 14.7 GB if you don't have the base model yet. To use another model that supports tool calling,
change `claims.agent.model` in `src/main/resources/application.properties`.

### 2. Run the demo: 6 claims, about 3 minutes

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

The web app keeps running afterwards. Press `Ctrl+C` to stop it.

### 3. Or use the API

Start the app:

```powershell
.\mvnw.cmd spring-boot:run
```

Then, in a second terminal:

```powershell
$claim = @{ text = "My car was hit on 12 December 2026. Policy MV-20391."; documents = @("PHOTOS") } | ConvertTo-Json
Invoke-RestMethod http://localhost:8080/claims -Method Post -ContentType "application/json" -Body $claim | ConvertTo-Json -Depth 5
```

Document types: `PHOTOS`, `POLICE_REPORT`, `VEHICLE_REGISTRATION`, `OTHER`.

### 4. Or use Postman

With the app running, import
[postman/claims-agent.postman_collection.json](postman/claims-agent.postman_collection.json) into Postman. It has 8
sample claims and 3 invalid requests, and checks each response for you. See the
[Postman guide](docs/3-TESTING.md#postman).

### Turn the model on and off

Qwen uses about 16 GB of RAM while it's loaded. You don't need to load it yourself: if Ollama is running, the first
claim loads it, and Ollama unloads it after about 5 minutes without use.

| To | Do this |
|---|---|
| Start Ollama | Open **Ollama** from the Start menu, or run `ollama serve` and leave the terminal open |
| Load Qwen early, so the first claim isn't slow | `ollama run qwen-code "hi"` |
| See what is loaded | `ollama ps` |
| Unload Qwen and free the RAM | `ollama stop qwen-code` |
| Stop Ollama completely | Right-click the Ollama icon near the clock and choose **Quit Ollama**, or press `Ctrl+C` where `ollama serve` runs |

Stopping the claims app doesn't unload Qwen, and the next claim loads it again. To keep it off, stop the app and run
`ollama stop qwen-code`. Unloading keeps the model on disk, so nothing is downloaded again.

### If something goes wrong

| Problem | Likely cause |
|---|---|
| Connection refused on port 11434 | Ollama isn't running |
| Model `qwen-code` not found | Do step 1 |
| Every step takes 40 seconds or more | Another program is using Qwen. This happened with a VS Code chat stuck in a loop |
| `ConflictingBeanDefinitionException` at startup | Old compiled classes are left over after files moved. Stop the app and run `.\mvnw.cmd clean` |
| Port 8080 already in use | Change `server.port` in `application.properties` |

## Before using it for real

- **Use an official model.** The current one is a community version with its refusals removed, which is hard to
  justify to an auditor.
- The API has no login. It listens only on this computer (`server.address=127.0.0.1`).
- The log contains claim text. Real claims contain personal data, so plan for privacy rules first.
- Policies are hard-coded in `PolicyRepository`.
