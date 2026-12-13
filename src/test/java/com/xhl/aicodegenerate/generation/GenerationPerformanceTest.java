package com.xhl.aicodegenerate.generation;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import com.xhl.aicodegenerate.entity.App;
import com.xhl.aicodegenerate.entity.User;
import com.xhl.aicodegenerate.service.AppService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 只测受控输出经过真实任务服务和隔离 Redis 的开销，不代表模型或真实页面生成耗时。 */
@EnabledIfSystemProperty(named = "generation.benchmark", matches = "true")
class GenerationPerformanceTest {
    @TempDir Path temporary;

    @Test void measuresTaskProcessingWithFixedOutput() throws Exception {
        RedisTaskStoreTest.openRedis();
        var samples = new ArrayList<Map<String, Object>>();
        String chunk = "受控生成片段-0123456789-abcdefghij\n";
        int chunks = 10_000;
        String expected = chunk.repeat(chunks);
        User user = new User();
        user.setId(77L);
        try {
            for (int sample = 0; sample < 9; sample++) {
                long appId = 800L + sample;
                AppService apps = mock(AppService.class);
                App app = new App();
                app.setId(appId); app.setUserId(user.getId());
                app.setCodeGenType("html"); app.setGenerationMode("standard");
                when(apps.getById(appId)).thenReturn(app);
                RedisTaskStore store = spy(new RedisTaskStore(RedisTaskStoreTest.template));
                GenerationTaskRunner runner = (task, run, output, progress) -> {
                    for (int i = 0; i < chunks; i++) output.accept(chunk);
                    Files.writeString(run.root().resolve("index.html"), "<html><body>受控任务结果</body></html>");
                };
                try (var service = new GenerationTaskService(store,
                        new GenerationWorkspace(store, temporary.resolve("tasks"), temporary.resolve("legacy")),
                        apps, runner, Duration.ofMinutes(2))) {
                    long start = System.nanoTime();
                    var task = service.start(appId, "固定任务性能样本", UUID.randomUUID().toString(), user);
                    GenerationTask result;
                    do {
                        result = store.load(task.getId());
                        assertTrue(System.nanoTime() - start < Duration.ofMinutes(2).toNanos());
                        if (!result.getStatus().terminal()) TimeUnit.MILLISECONDS.sleep(5);
                    } while (!result.getStatus().terminal());
                    long elapsed = System.nanoTime() - start;
                    assertEquals(TaskStatus.SUCCEEDED, result.getStatus(), result.getMessage());
                    assertEquals(expected, result.getOutput());
                    assertEquals(task.getId(), store.published(appId));
                    var row = new LinkedHashMap<String, Object>();
                    row.put("warmup", sample < 2);
                    row.put("durationMs", elapsed / 1_000_000.0);
                    row.put("ownershipReads", calls(store, "owns"));
                    row.put("executionChecks", calls(store, "canExecute"));
                    row.put("stopReads", calls(store, "stopRequested"));
                    row.put("snapshotWrites", calls(store, "save"));
                    samples.add(row);
                }
            }
            var report = new LinkedHashMap<String, Object>();
            report.put("scope", "受控文本的真实后台任务处理；不含模型、构建和浏览器");
            report.put("chunks", chunks);
            report.put("outputCharacters", expected.length());
            report.put("outputSha256", DigestUtil.sha256Hex(expected));
            report.put("javaVersion", System.getProperty("java.version"));
            report.put("samples", samples);
            String destination = System.getProperty("generation.benchmark.report");
            assertNotNull(destination, "必须指定报告路径，防止样本丢失");
            Path reportPath = Path.of(destination);
            Files.createDirectories(reportPath.toAbsolutePath().getParent());
            Files.writeString(reportPath, JSONUtil.toJsonPrettyStr(report));
        } finally {
            RedisTaskStoreTest.closeRedis();
        }
    }

    private long calls(RedisTaskStore store, String method) {
        return mockingDetails(store).getInvocations().stream()
                .filter(invocation -> method.equals(invocation.getMethod().getName())).count();
    }
}
