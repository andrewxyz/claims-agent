# 1. Build it step by step

## Tools used

| Tool | Version | Job |
|---|---|---|
| Java | 21 | Language |
| Spring Boot | 4.2.0 | App framework and web API |
| Spring AI | 2.1.0 | Talks to Ollama, turns Java methods into tools |
| Ollama | 0.40.22 | Runs the model on your computer |
| Qwen3 30B-A3B Instruct (Q3) | 14.7 GB | Chooses tools and writes text |
| bge-m3 | about 1.2 GB | Embeddings for RAG. **Planned, not used yet** |

Qwen3 30B-A3B was chosen because it supports tool calling and uses only about 3B of its 30B parameters per token, so
it runs at a usable speed without a graphics card.

## Step 1: Run a model locally

Install Ollama, then create the model from the Modelfile:

```powershell
ollama create qwen-code -f ollama/Modelfile
```

`num_ctx 16384` sets how much text the model can see at once (16,384 tokens). Ollama used 4,096 by default on this
laptop, which is small for an agent because the conversation grows with every step.

## Step 2: Create the Spring Boot project

On [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, with the dependencies **Spring Web**
and **Ollama**. That gives you `spring-boot-starter-webmvc` and `spring-ai-starter-model-ollama` in `pom.xml`.

## Step 3: Configure it

In `application.properties`:

```properties
spring.ai.ollama.base-url=http://localhost:11434
spring.http.clients.read-timeout=5m
claims.agent.model=qwen-code
claims.agent.num-ctx=16384
claims.agent.max-steps=8
```

The long timeout matters: a local model can take a while to answer.

## Step 4: Make the data and one tool

Create `Policy` and `PolicyRepository` with a few made-up policies. Then write a normal Java method and describe it
for the model:

```java
@Tool(description = "Look up a policy and check whether it was active on the incident date.")
public String checkPolicy(
        @ToolParam(description = "Policy number exactly as written in the claim") String policyNumber,
        @ToolParam(description = "The customer's own words for the incident date") String incidentDateQuote) { ... }
```

The model never sees your Java code. It sees only the tool's name, descriptions and parameters, so **the descriptions
are part of your prompt**. Spring AI builds that list with `ToolCallbacks.from(tools)`.

## Step 5: Write the loop

This is the heart of an agent, shortened from `ClaimsAgent`:

```java
for (int step = 1; step <= maxSteps && tools.review().isEmpty(); step++) {
    AssistantMessage reply = chatModel.call(new Prompt(List.copyOf(messages), chatOptions)).getResult().getOutput();
    messages.add(reply);
    for (AssistantMessage.ToolCall call : reply.getToolCalls()) {
        String result = run(byName.get(call.name()), call);          // Java runs the tool
        results.add(new ToolResponseMessage.ToolResponse(call.id(), call.name(), result));
    }
    messages.add(ToolResponseMessage.builder().responses(results).build());
}
```

The model doesn't run anything. It only replies "please call `checkPolicy` with these values". Java decides whether
to do it. Spring AI also has higher-level ways to run tools for you; the loop is written by hand here so you can see it.

## Step 6: Add the other tools and the limits

Add `checkDocuments`, `draftMessage` and `submitForReview`. Then make each tool refuse bad calls by returning
`ERROR: ...` text. The error goes back to the model, which usually corrects itself on the next step.

## Step 7: Test without the model

Tools are plain Java, so `ClaimToolsTests` tests them directly. `ClaimsAgentTests` tests the loop with a scripted
fake model. Both run in seconds, without Ollama.

## Step 8: Measure with the real model

Write claims with the expected answers **before** running them, then score every field. See [Testing](3-TESTING.md).
This step found problems that the demo had hidden.

## Step 9: Add RAG (not done yet)

See [RAG next steps](5-RAG-NEXT-STEPS.md) for how embeddings work and how to use bge-m3.
