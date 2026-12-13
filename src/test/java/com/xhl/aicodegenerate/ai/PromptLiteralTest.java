package com.xhl.aicodegenerate.ai;

import com.xhl.aicodegenerate.langgraph4j.ai.CodeQualityCheckService;
import com.xhl.aicodegenerate.langgraph4j.ai.ImageCollectionPlanService;
import com.xhl.aicodegenerate.langgraph4j.ai.ImageCollectionService;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.service.AiServices;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PromptLiteralTest {
    private static final String CODE = "<template>{{t.name}} {{用户.名称}} {{missing}}</template>";
    private final AtomicReference<String> received = new AtomicReference<>();

    @Test void qualityCheckReceivesVueInterpolationAsSourceText() {
        var service = service(CodeQualityCheckService.class, "{\"isValid\":true,\"errors\":[],\"suggestions\":[]}");
        assertTrue(service.checkCodeQuality(CODE).getIsValid());
        assertTrue(received.get().contains(CODE));
    }

    @Test void imagePlanningAndCollectionPreserveLiteralRequirements() {
        var plan = service(ImageCollectionPlanService.class,
                "{\"contentImageTasks\":[],\"diagramTasks\":[],\"logoTasks\":[]}");
        assertNotNull(plan.planImageCollection(CODE));
        assertTrue(received.get().contains(CODE));
        assertEquals("无需收集图片", service(ImageCollectionService.class, "无需收集图片").collectImages(CODE));
        assertTrue(received.get().contains(CODE));
    }

    @Test void directRoutingAlsoPreservesLiteralRequirements() {
        var routing = service(AiCodeGenTypeRoutingService.class, "VUE_PROJECT");
        assertEquals(com.xhl.aicodegenerate.model.enums.CodeGenTypeEnum.VUE_PROJECT, routing.routeCodeGenType(CODE));
        assertTrue(received.get().contains(CODE));
    }

    private <T> T service(Class<T> type, String response) {
        ChatModel model = new ChatModel() {
            @Override public ChatResponse doChat(ChatRequest request) {
                received.set(request.messages().stream().filter(UserMessage.class::isInstance)
                        .map(UserMessage.class::cast).map(UserMessage::singleText).reduce((first, last) -> last).orElseThrow());
                return ChatResponse.builder().aiMessage(AiMessage.from(response)).build();
            }
        };
        return AiServices.builder(type).chatModel(model).build();
    }
}
