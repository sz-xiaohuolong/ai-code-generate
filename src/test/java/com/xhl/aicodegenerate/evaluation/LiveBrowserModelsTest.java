package com.xhl.aicodegenerate.evaluation;

import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LiveBrowserModelsTest {
    @Test void separateSlotsKeepWireSettingsAndShareOneNonResettableBudget() throws Exception {
        var received = new CopyOnWriteArrayList<cn.hutool.json.JSONObject>();
        var paths = new CopyOnWriteArrayList<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try {
                var request = cn.hutool.json.JSONUtil.parseObj(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                received.add(request); paths.add(exchange.getRequestURI().getPath());
                boolean streaming = request.getBool("stream", false);
                String body = streaming ? "data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"完成\"},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n"
                        : "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"完成\"},\"finish_reason\":\"stop\"}]}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", streaming ? "text/event-stream" : "application/json");
                exchange.sendResponseHeaders(200, bytes.length); exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        var environment = new LinkedHashMap<String, String>();
        for (String slot : List.of("PRIMARY", "ROUTING", "STANDARD", "REASONING")) {
            environment.put("S2_" + slot + "_BASE_URL", "http://127.0.0.1:" + server.getAddress().getPort() + "/" + slot.toLowerCase());
            environment.put("S2_" + slot + "_API_KEY", "local-fixture-secret");
            environment.put("S2_" + slot + "_NAME", "fixture-" + slot.toLowerCase());
            environment.put("S2_" + slot + "_MAX_OUTPUT_TOKENS", slot.equals("ROUTING") ? "100" : "4096");
        }
        environment.put("S2_STANDARD_THINKING", "disabled"); environment.put("S2_REASONING_THINKING", "enabled");
        var budget = new EvaluationBudget(4, Duration.ofSeconds(10));
        try (var live = new LiveBrowserModels(environment, budget)) {
            var request = ChatRequest.builder().messages(UserMessage.from("本地协议检查")).build();
            live.models().primary().chat(request); live.models().routing().chat(request);
            stream(live.models().standard(), request); stream(live.models().reasoning(), request);
            assertThrows(RuntimeException.class, () -> live.models().primary().chat(request));
            assertEquals(4, budget.modelCalls()); assertEquals(4, received.size());
            assertEquals(List.of("/primary/chat/completions", "/routing/chat/completions", "/standard/chat/completions", "/reasoning/chat/completions"), paths);
            assertEquals(100, received.get(1).getInt("max_tokens"));
            assertTrue(received.stream().allMatch(body -> body.getInt("max_tokens") <= 4096));
            assertEquals("disabled", received.get(2).getJSONObject("thinking").getStr("type"));
            assertEquals("enabled", received.get(3).getJSONObject("thinking").getStr("type"));
            assertFalse(live.metadata().toString().contains("local-fixture-secret"));
        } finally { server.stop(0); }
    }

    private void stream(StreamingChatModel model, ChatRequest request) throws Exception {
        var result = new CompletableFuture<ChatResponse>();
        model.chat(request, new StreamingChatResponseHandler() {
            @Override public void onCompleteResponse(ChatResponse response) { result.complete(response); }
            @Override public void onError(Throwable error) { result.completeExceptionally(error); }
        });
        assertEquals("完成", result.get(3, TimeUnit.SECONDS).aiMessage().text());
    }
}
