package it.octogram.android.noir.api;

/**
 * Pure backend contract between NOIR Messenger (Android) and NOIR AI Backend.
 * <p>
 * Note: The Android client never speaks MCP directly. Any MCP server integration
 * stays exclusively on the NOIR AI Backend side.
 */
public interface NoirAiBackendApi {

    NoirAiModels.BackendHealthStatus checkHealth() throws NoirAiException;

    NoirAiModels.AiAgentResponse sendMessage(NoirAiModels.AiAgentRequest request) throws NoirAiException;

    NoirAiModels.ActionDecisionResponse submitActionDecision(NoirAiModels.ActionDecisionRequest request) throws NoirAiException;
}
