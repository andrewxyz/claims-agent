package com.example.claims.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import com.example.claims.model.AgentResult;
import com.example.claims.model.DocumentType;
import com.example.claims.model.ReviewStatus;
import com.example.claims.repository.PolicyRepository;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

/** Tests the loop with a scripted model, so Ollama is not needed. */
class ClaimsAgentTests {

    private final ChatModel chatModel = mock(ChatModel.class);
    private final ClaimsAgent agent = new ClaimsAgent(chatModel, new PolicyRepository(), "test", 4096, 5);

    @Test
    void runsToolsUntilTheClaimIsHandedOver() {
        when(chatModel.call(any(Prompt.class))).thenReturn(
                call("checkPolicy", "{\"policyNumber\":\"MV-20391\",\"incidentDateQuote\":\"12 December 2026\"}"),
                call("approveClaim", "{}"),
                call("checkDocuments", "{\"claimType\":\"COLLISION\"}"),
                call("draftMessage", "{\"text\":\"Dear customer, please send the police report.\"}"),
                call("submitForReview", "{\"status\":\"WAITING_FOR_DOCUMENTS\",\"summary\":\"ok\"}"));

        AgentResult result = agent.handle("Hit on 12 December 2026", Set.of(DocumentType.PHOTOS));

        assertThat(result.status()).isEqualTo(ReviewStatus.WAITING_FOR_DOCUMENTS);
        assertThat(result.trace()).hasSize(5);
        assertThat(result.trace().get(1).result()).contains("unknown tool");
        assertThat(result.trace().get(2).result()).contains("MISSING: police report");
    }

    @Test
    void stopsAtTheStepLimit() {
        when(chatModel.call(any(Prompt.class))).thenReturn(call("draftMessage", "{\"text\":\"hi\"}"));

        assertThat(agent.handle("claim", Set.of()).status()).isNull();
        verify(chatModel, times(5)).call(any(Prompt.class));
    }

    private static ChatResponse call(String tool, String arguments) {
        AssistantMessage message = AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", tool, arguments))).build();
        return new ChatResponse(List.of(new Generation(message)));
    }
}
