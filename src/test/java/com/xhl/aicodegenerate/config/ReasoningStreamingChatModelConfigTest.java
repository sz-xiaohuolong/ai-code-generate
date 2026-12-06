package com.xhl.aicodegenerate.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReasoningStreamingChatModelConfigTest {
    @Test void createsReasoningModelWhenBothHttpClientsAreInstalled() {
        var configuration = new ReasoningStreamingChatModelConfig();
        configuration.setApiKey("local-test-key");
        configuration.setBaseUrl("http://127.0.0.1:9/v1");
        var model = configuration.reasoningStreamingChatModel();
        assertEquals("deepseek-v4-flash", model.defaultRequestParameters().modelName());
        assertEquals(8192, model.defaultRequestParameters().maxOutputTokens());
    }
}
