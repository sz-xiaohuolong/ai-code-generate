package com.xhl.aicodegenerate.service;

import com.xhl.aicodegenerate.service.impl.ProjectDownloadServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class ProjectDownloadServiceTest {
    @TempDir Path temporary;

    @Test void archiveKeepsSourceAndExcludesDependenciesSecretsAndSymbolicLinks() throws Exception {
        Path root = Files.createDirectory(temporary.resolve("project"));
        Files.writeString(root.resolve("index.html"), "有效源码");
        Files.writeString(root.resolve(".env"), "不应打包的本地配置");
        Files.createDirectories(root.resolve("node_modules"));
        Files.writeString(root.resolve("node_modules/library.js"), "依赖");
        Path outside = Files.writeString(temporary.resolve("outside.txt"), "项目外测试标记");
        Files.createSymbolicLink(root.resolve("linked-file.txt"), outside);
        Path outsideDirectory = Files.createDirectory(temporary.resolve("outside-directory"));
        Files.writeString(outsideDirectory.resolve("marker.txt"), "项目外测试标记");
        Files.createSymbolicLink(root.resolve("linked-directory"), outsideDirectory);
        var response = new MockHttpServletResponse();
        new ProjectDownloadServiceImpl().downloadProjectAsZip(root.toString(), "source", response);
        var names = new HashSet<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
                assertFalse(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("项目外测试标记"));
            }
        }
        assertTrue(names.contains("index.html"), names.toString());
        assertFalse(names.stream().anyMatch(name -> name.contains("linked-") || name.contains("node_modules") || name.endsWith(".env")));
        assertEquals("application/zip", response.getContentType());
    }
}
