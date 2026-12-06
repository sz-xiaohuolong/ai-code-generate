package com.xhl.aicodegenerate.langgraph4j;

import com.xhl.aicodegenerate.langgraph4j.node.CodeQualityCheckNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

class CodeQualityCheckNodeTest {

    @TempDir
    Path tempDir;

    @Test
    void readAndConcatenateCodeFilesShouldIncludeCodeFilesAndSkipBuildArtifacts() throws Exception {
        Files.writeString(tempDir.resolve("index.html"), "<html></html>");
        Files.writeString(tempDir.resolve("style.css"), "body { color: #333; }");
        Files.createDirectories(tempDir.resolve("dist"));
        Files.writeString(tempDir.resolve("dist").resolve("bundle.js"), "console.log('skip');");
        Files.writeString(tempDir.resolve("README.md"), "# skip");

        String content = CodeQualityCheckNode.readAndConcatenateCodeFiles(tempDir.toString());

        Assertions.assertTrue(content.contains("## 文件: index.html"));
        Assertions.assertTrue(content.contains("## 文件: style.css"));
        Assertions.assertFalse(content.contains("bundle.js"));
        Assertions.assertFalse(content.contains("README.md"));
    }

    @Test
    void readAndConcatenateCodeFilesShouldReturnBlankWhenNoCodeFileExists() throws Exception {
        Files.writeString(tempDir.resolve("README.md"), "# skip");

        String content = CodeQualityCheckNode.readAndConcatenateCodeFiles(tempDir.toString());

        Assertions.assertTrue(content.isBlank());
    }

    @Test
    void collectionDoesNotFollowSymbolicLinksOrIncludeDependencySource() throws Exception {
        Files.writeString(tempDir.resolve("index.html"), "有效页面");
        Path outside = Files.createTempFile("quality-outside-", ".vue");
        try {
            Files.writeString(outside, "项目外测试标记");
            Files.createSymbolicLink(tempDir.resolve("linked.vue"), outside);
            Files.createDirectories(tempDir.resolve("node_modules/nested"));
            Files.writeString(tempDir.resolve("node_modules/nested/dependency.vue"), "依赖内部源码");
            String content = CodeQualityCheckNode.readAndConcatenateCodeFiles(tempDir.toString());
            Assertions.assertTrue(content.contains("有效页面"));
            Assertions.assertFalse(content.contains("项目外测试标记"));
            Assertions.assertFalse(content.contains("依赖内部源码"));
        } finally { Files.deleteIfExists(outside); }
    }

    @Test
    void qualityPayloadKeepsProjectConfigurationWithoutDependencyLockTree() throws Exception {
        String content = CodeQualityCheckNode.readAndConcatenateCodeFiles("evaluation/fixtures/tasks/base");
        System.out.println("真实 Vue 夹具的质检输入字符数：" + content.length());
        Assertions.assertTrue(content.contains("## 文件: package.json"));
        Assertions.assertTrue(content.contains("## 文件: src/App.vue"));
        Assertions.assertTrue(content.contains("## 文件: vite.config.js"));
        Assertions.assertFalse(content.contains("## 文件: package-lock.json"));
    }
}
