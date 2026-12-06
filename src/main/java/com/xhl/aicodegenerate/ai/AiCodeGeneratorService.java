package com.xhl.aicodegenerate.ai;

import com.xhl.aicodegenerate.ai.model.HtmlCodeResult;
import com.xhl.aicodegenerate.ai.model.MultiFileCodeResult;
import com.xhl.aicodegenerate.ai.guardrail.RetryOutputGuardrail;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.service.guardrail.OutputGuardrails;
import reactor.core.publisher.Flux;


//仅作为 AI 调用接口，不写复杂逻辑
//LangChain4j 的声明式接口，没有手写实现类
public interface AiCodeGeneratorService {

    /**
     * 生成html代码
     *
     * @param memoryId    记忆 id
     * @param userMessage 用户消息
     * @return
     */
    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    @OutputGuardrails(value = RetryOutputGuardrail.class, maxRetries = 3)
    @UserMessage("{{userMessage}}")
    HtmlCodeResult generateHtmlCode(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);

    /**
     * 生成 HTML 原始文本。
     * <p>
     * 用于结构化输出偶发解析失败时兜底，再交给本地 CodeParser 解析代码块。
     * </p>
     */
    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    @OutputGuardrails(value = RetryOutputGuardrail.class, maxRetries = 3)
    @UserMessage("{{userMessage}}")
    String generateHtmlCodeRaw(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);

    /**
     * 生成 HTML 原始文本（无对话记忆）。
     * <p>
     * 用于工作流兜底生成，避免结构化生成失败后的历史上下文污染第二次请求。
     * </p>
     */
    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    @OutputGuardrails(value = RetryOutputGuardrail.class, maxRetries = 3)
    @UserMessage("{{userMessage}}")
    String generateHtmlCodeRaw(@V("userMessage") String userMessage);


    /**
     * 生成多文件代码
     *
     * @param memoryId    记忆 id
     * @param userMessage 用户消息
     * @return
     */
    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    @OutputGuardrails(value = RetryOutputGuardrail.class, maxRetries = 3)
    @UserMessage("{{userMessage}}")
    MultiFileCodeResult generateMultiFileCode(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);

    /**
     * 生成多文件原始文本。
     * <p>
     * 用于结构化输出偶发解析失败时兜底，再交给本地 CodeParser 解析代码块。
     * </p>
     */
    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    @OutputGuardrails(value = RetryOutputGuardrail.class, maxRetries = 3)
    @UserMessage("{{userMessage}}")
    String generateMultiFileCodeRaw(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);

    /**
     * 生成多文件原始文本（无对话记忆）。
     * <p>
     * 用于工作流兜底生成，避免结构化生成失败后的历史上下文污染第二次请求。
     * </p>
     */
    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    @OutputGuardrails(value = RetryOutputGuardrail.class, maxRetries = 3)
    @UserMessage("{{userMessage}}")
    String generateMultiFileCodeRaw(@V("userMessage") String userMessage);


    /**
     * 生成 HTML 代码（流式）
     *
     * @param memoryId    记忆 id
     * @param userMessage 用户消息
     * @return 生成的代码结果
     */
    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    @UserMessage("{{userMessage}}")
    Flux<String> generateHtmlCodeStream(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);

    /**
     * 生成多文件代码（流式）
     *
     * @param memoryId    记忆 id
     * @param userMessage 用户消息
     * @return 生成的代码结果
     */
    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    @UserMessage("{{userMessage}}")
    Flux<String> generateMultiFileCodeStream(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);


    /**
     * 生成 Vue 项目代码（流式）
     *
     * @param memoryId    记忆 id
     * @param userMessage 用户消息
     * @return 生成过程的流式响应
     */
    @SystemMessage(fromResource = "prompt/codegen-vue-project-system-prompt.txt")
    @UserMessage("{{userMessage}}")
    Flux<String> generateVueProjectCodeStream(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);

    /**
     * 生成 Vue 项目代码（TokenStream）
     * <p>
     * Vue 工程模式依赖工具调用写文件，TokenStream 能拿到工具调用开始、工具调用完成等事件，
     * 便于前端更早看到文件写入进度。
     * </p>
     *
     * @param memoryId    记忆 id
     * @param userMessage 用户消息
     * @return 生成过程的 TokenStream
     */
    @SystemMessage(fromResource = "prompt/codegen-vue-project-system-prompt.txt")
    @UserMessage("{{userMessage}}")
    TokenStream generateVueProjectCodeTokenStream(@MemoryId AppChatMemoryId memoryId, @V("userMessage") String userMessage);


}
