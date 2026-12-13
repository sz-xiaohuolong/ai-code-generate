package com.xhl.aicodegenerate.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xhl.aicodegenerate.controller.KnowledgeController;
import com.xhl.aicodegenerate.generation.DefaultGenerationTaskRunner;
import com.xhl.aicodegenerate.generation.GenerationTask;
import com.xhl.aicodegenerate.knowledge.*;
import com.xhl.aicodegenerate.service.UserService;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.output.TokenUsage;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 真实知识存储、检索选择和请求投影；已发布资料、查询模型与向量返回为明确受控边界。 */
final class KnowledgeBrowserFixture {
    private static final String PROFILE = "fixture-knowledge-ui-v1";
    private final KnowledgeProperties properties = new KnowledgeProperties();
    private final KnowledgeStore store;
    private final JdbcTemplate jdbc;
    private final String text;
    private final String documentName;
    private final List<ChatRequest> modelRequests = new CopyOnWriteArrayList<>();
    private final AtomicInteger queryCalls = new AtomicInteger();
    private final AtomicInteger retrievalCalls = new AtomicInteger();

    KnowledgeBrowserFixture(DataSource dataSource, String caseId) {
        properties.setEnabled(true);
        store = new KnowledgeStore(dataSource, properties);
        jdbc = new JdbcTemplate(dataSource);
        text = "PRIVATE_UI_" + caseId + "_V1：保留此前功能和本轮要求中的交互，资料仅用于本轮受控测试。";
        documentName = "受控参考-" + caseId + ".md";
    }

    EvaluationModelSet models(EvaluationModelSet delegate) {
        return new EvaluationModelSet(delegate.primary(), delegate.routing(), checked(delegate.standard()), checked(delegate.reasoning()));
    }

    private StreamingChatModel checked(StreamingChatModel delegate) {
        return new StreamingChatModel() {
            @Override public ChatRequestParameters defaultRequestParameters() { return delegate.defaultRequestParameters(); }
            @Override public void doChat(ChatRequest request, StreamingChatResponseHandler handler) {
                modelRequests.add(request);
                delegate.chat(request, handler);
            }
        };
    }

    void install(EvaluationRuntime runtime, ApplicationContext parent, EvaluationBudget budget) {
        long owner = runtime.user().getId();
        var work = store.upload(owner, documentName, text.getBytes(StandardCharsets.UTF_8), UUID.randomUUID().toString(), null, null);
        assertTrue(store.publish(work.operation(), PROFILE, 1));
        var source = new KnowledgeTypes.Source(work.version().documentId(), work.version().id(), 1, documentName,
                work.operation().buildId(), work.operation().buildId() + ":0:" + text.length(), text, 0.95);
        var embedding = mock(OllamaKnowledgeEmbedding.class);
        when(embedding.embed("查阅已发布资料", true)).thenReturn(new OllamaKnowledgeEmbedding.Result(Embedding.from(new float[]{1, 0}), null, PROFILE));
        var index = mock(ChromaKnowledgeIndex.class);
        when(index.search(eq(work.collectionKey()), eq(List.of(work.operation().buildId())), eq(PROFILE), any())).thenAnswer(call -> {
            retrievalCalls.incrementAndGet(); return List.of(source);
        });
        var retrieval = new KnowledgeRetrievalService(store, embedding, index, properties);
        StreamingChatModel planner = new StreamingChatModel() {
            @Override public void doChat(ChatRequest request, StreamingChatResponseHandler handler) {
                budget.reserveModelCall(); queryCalls.incrementAndGet();
                assertEquals(List.of("searchKnowledge"), request.toolSpecifications().stream().map(tool -> tool.name()).toList());
                handler.onCompleteResponse(ChatResponse.builder().aiMessage(AiMessage.from(ToolExecutionRequest.builder()
                                .id("fixture-knowledge-query").name("searchKnowledge").arguments("{\"query\":\"查阅已发布资料\"}").build()))
                        .modelName("fixture-knowledge-query-v1").tokenUsage(new TokenUsage(11, 7)).build());
            }
        };
        var preparation = new KnowledgePreparation(store, retrieval, planner, new ObjectMapper());
        ReflectionTestUtils.setField(preparation, "environment", parent.getEnvironment());
        ReflectionTestUtils.setField(parent.getBean(DefaultGenerationTaskRunner.class), "knowledgePreparation", preparation);
    }

    KnowledgeController controller(ApplicationContext parent) {
        // 本矩阵从已发布资料开始；上传处理不属于这组测试，已有专用入库检查。
        return new KnowledgeController(store, mock(KnowledgeDocumentService.class), parent.getBean(UserService.class), properties);
    }

    Map<String, Object> verify(EvaluationRuntime runtime, GenerationTask task) {
        assertEquals(1, queryCalls.get()); assertEquals(1, retrievalCalls.get());
        int generationCalls = 0; int imagePlanningCalls = 0;
        for (var request : modelRequests) {
            boolean images = request.messages().stream().filter(SystemMessage.class::isInstance).map(SystemMessage.class::cast)
                    .anyMatch(message -> message.text().contains("图片素材规划助手"));
            if (images) {
                imagePlanningCalls++;
                assertFalse(request.messages().toString().contains(text), "图片规划不能接触私有片段");
            } else {
                generationCalls++;
                assertTrue(request.messages().toString().contains(text), "每次生成／质检／工具续调均须携带固定 V1 资料");
            }
            assertFalse(request.toolSpecifications().stream().anyMatch(tool -> tool.name().equals("searchKnowledge")));
        }
        assertTrue(generationCalls > 0);
        assertEquals("workflow".equals(task.getGenerationMode()) ? 1 : 0, imagePlanningCalls);
        var reference = store.reference(runtime.user().getId(), task.getId());
        assertEquals(task.getAppId().longValue(), reference.appId()); assertEquals("SUBMITTED", reference.state());
        assertEquals(task.getUserMessageId(), reference.userMessageId()); assertEquals(task.getAiMessageId(), reference.aiMessageId());
        assertEquals(1, reference.items().size()); assertEquals(text, reference.items().getFirst().text());
        assertEquals(documentName, reference.items().getFirst().documentName()); assertEquals(1, reference.items().getFirst().versionNo());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM chat_history WHERE appId=? AND LOCATE(?,message)>0", Integer.class, task.getAppId(), text));
        return Map.of("queryCalls", queryCalls.get(), "retrievalCalls", retrievalCalls.get(), "generationRequests", generationCalls,
                "imagePlanningRequests", imagePlanningCalls,
                "state", reference.state(), "documentName", documentName, "versionNo", 1, "text", text);
    }

    String text() { return text; }
}
