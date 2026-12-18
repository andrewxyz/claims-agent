package com.example.claims.model;

/** One step of the agent loop, for the trace. tool and arguments are null when the model chose no tool. */
public record AgentStep(int number, String tool, String arguments, String result, double modelSeconds) {
}
