package com.xhl.aicodegenerate.langgraph4j.node;

import cn.hutool.core.util.StrUtil;
import com.xhl.aicodegenerate.langgraph4j.ai.CodeQualityCheckService;
import com.xhl.aicodegenerate.langgraph4j.model.QualityResult;
import com.xhl.aicodegenerate.langgraph4j.state.WorkflowContext;
import com.xhl.aicodegenerate.model.enums.CodeGenTypeEnum;
import com.xhl.aicodegenerate.utils.SpringContextUtil;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.action.AsyncNodeAction;
import org.bsc.langgraph4j.prebuilt.MessagesState;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import java.util.List;

import static org.bsc.langgraph4j.action.AsyncNodeAction.node_async;

/**
 * 代码质量检查节点。
 */
@Slf4j
@Component
public class CodeQualityCheckNode {

    private static final List<String> CODE_EXTENSIONS = List.of(
            ".html", ".htm", ".css", ".js", ".json", ".vue", ".ts", ".jsx", ".tsx"
    );
    // 锁文件由真实 npm 安装和构建处理，不重复将依赖树发送给质检模型。
    private static final Set<String> DEPENDENCY_LOCK_FILES = Set.of("package-lock.json", "npm-shrinkwrap.json");

    public static AsyncNodeAction<MessagesState<String>> create() {
        return node_async(state -> {
            WorkflowContext context = WorkflowContext.getContext(state);
            log.info("执行节点: 代码质量检查");
            context.setCurrentStep("代码质量检查");
            context.setQualityCheckSkippedReason(null);
            QualityResult qualityResult;
            try {
                String codeContent = readAndConcatenateCodeFiles(context.getGeneratedCodeDir());
                if (StrUtil.isBlank(codeContent)) {
                    qualityResult = QualityResult.builder()
                            .isValid(false)
                            .errors(List.of("未找到可检查的代码文件"))
                            .suggestions(List.of("请确认代码生成节点已成功保存文件"))
                            .build();
                } else {
                    CodeQualityCheckService qualityCheckService = context.getTaskId() == null
                            ? SpringContextUtil.getBean(CodeQualityCheckService.class)
                            : SpringContextUtil.getBean(com.xhl.aicodegenerate.generation.TaskChatServices.class)
                                .create(CodeQualityCheckService.class, context.getTaskId());
                    qualityResult = qualityCheckService.checkCodeQuality(codeContent);
                    if (qualityResult == null || qualityResult.getIsValid() == null) {
                        context.setQualityCheckSkippedReason("质检模型返回不完整，已跳过检查");
                        qualityResult = QualityResult.builder()
                                .isValid(true)
                                .errors(List.of())
                                .suggestions(List.of("质检模型未返回完整结构，已按通过处理"))
                                .build();
                    }
                }
            } catch (Exception e) {
                context.setQualityCheckSkippedReason("质检服务不可用，已跳过检查");
                log.warn("代码质量检查异常，放行后续流程: {}", e.getMessage(), e);
                qualityResult = QualityResult.builder()
                        .isValid(true)
                        .errors(List.of())
                        .suggestions(List.of("质检服务异常，已跳过本次质检: " + e.getMessage()))
                        .build();
            }
            context.setQualityResult(qualityResult);
            if (!Boolean.TRUE.equals(qualityResult.getIsValid())
                    && context.getQualityCheckRetryCount() != null
                    && context.getQualityCheckRetryCount() >= WorkflowContext.MAX_QUALITY_RETRY_COUNT) {
                context.setErrorMessage("代码质检失败，已达到最大重试次数");
            }
            if (Boolean.TRUE.equals(qualityResult.getIsValid())
                    && (context.getGenerationType() == CodeGenTypeEnum.HTML
                    || context.getGenerationType() == CodeGenTypeEnum.MULTI_FILE)) {
                context.setBuildResultDir(context.getGeneratedCodeDir());
            }
            return WorkflowContext.saveContext(context);
        });
    }

    public static String readAndConcatenateCodeFiles(String codeDir) {
        if (StrUtil.isBlank(codeDir)) return "";
        Path root = Path.of(codeDir);
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return "";
        List<Path> sources = new ArrayList<>();
        Set<String> excluded = Set.of("node_modules", "dist", "target", ".git");
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    return !dir.equals(root) && excluded.contains(dir.getFileName().toString())
                            ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (attrs.isRegularFile() && !name.startsWith(".") && !DEPENDENCY_LOCK_FILES.contains(name)
                            && CODE_EXTENSIONS.stream().anyMatch(name::endsWith)) sources.add(file);
                    return FileVisitResult.CONTINUE;
                }
            });
            if (sources.isEmpty()) return "";
            StringBuilder content = new StringBuilder("# 项目文件结构和代码内容\n\n");
            for (Path file : sources.stream().sorted().toList()) {
                content.append("## 文件: ").append(root.relativize(file)).append("\n\n")
                        .append(Files.readString(file)).append("\n\n");
            }
            return content.toString();
        } catch (IOException error) {
            throw new UncheckedIOException("无法读取待检查的源码", error);
        }
    }
}
