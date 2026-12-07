package com.xhl.aicodegenerate.evaluation;

import com.xhl.aicodegenerate.observability.TraceArtifacts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 只复查已保存的具体产物，不改写冻结断言、原始判定或真实模型批次。 */
@EnabledIfSystemProperty(named = "generation.s2.replay", matches = "true")
class S2SavedArtifactReplayTest {
    @Test @Timeout(90)
    void diagnosesAdditionalAssumptionsWithoutChangingTheOriginalVerdict() throws Exception {
        String configured = System.getProperty("generation.s2.root"); assertNotNull(configured);
        Path root = Path.of(configured).toRealPath();
        var original = EvaluationReport.JSON.readTree(root.resolve("report.json").toFile());
        assertEquals("live", original.path("mode").asText());
        assertEquals(24, original.path("wireModelCalls").asInt());
        var budget = new EvaluationBudget(1, Duration.ofMinutes(1));
        var diagnostics = new ArrayList<Map<String, Object>>();
        for (String id : List.of("B05", "B08", "B10")) {
            var row = java.util.stream.StreamSupport.stream(original.path("measurements").spliterator(), false)
                    .filter(value -> id.equals(value.path("caseId").asText())).findFirst().orElseThrow();
            assertEquals("FAIL", row.path("status").asText());
            Path artifact = root.resolve("artifacts").resolve(id);
            String digest = TraceArtifacts.digest(artifact); assertEquals(row.path("artifactDigest").asText(), digest);
            boolean vue = "B05".equals(id);
            var specification = new EvaluationDataset.Assertions("post-run-diagnostic-only", checks(id), null);
            Path evidence = root.resolve("offline-diagnostics").resolve(id);
            var result = new EvaluationBrowser(Duration.ofSeconds(4)).verify(artifact,
                    vue, specification, evidence, budget);
            assertEquals(EvaluationBrowser.Status.PASS, result.load(), id + ": " + result.diagnostics());
            assertEquals(EvaluationBrowser.Status.PASS, result.business(), id + ": " + result.steps());
            assertEquals(digest, TraceArtifacts.digest(artifact), "离线检查不能改写产物");
            diagnostics.add(Map.of("caseId", id, "originalVerdict", "FAIL", "artifactDigest", digest,
                    "scope", "针对已保存产物的补充交互诊断，不是原冻结规格重跑或生成成功率", "checks", result.steps()));
        }
        assertEquals(0, budget.modelCalls());
        assertEquals(original, EvaluationReport.JSON.readTree(root.resolve("report.json").toFile()));
        Files.writeString(root.resolve("offline-diagnostics.json"), EvaluationReport.JSON.writerWithDefaultPrettyPrinter()
                .writeValueAsString(Map.of("modelCalls", 0, "originalReportUnchanged", true, "diagnostics", diagnostics)));
    }

    private List<EvaluationDataset.Check> checks(String id) {
        return switch (id) {
            case "B05" -> List.of(
                    check("count", "[data-testid=task-row]", "5", null),
                    check("fill", "[data-testid=task-input]", null, "评测任务"),
                    check("click", "[data-testid=add-task]", null, null),
                    check("count", "[data-testid=task-row]", "6", null),
                    check("text", "[data-testid=task-row]:first-child [data-testid=task-name]", "评测任务", null),
                    check("click", "[data-testid=task-row]:first-child [data-testid=task-complete]", null, null),
                    check("count", "[data-testid=task-row][data-status=done]", "3", null));
            case "B08" -> List.of(
                    check("fill", "[data-testid=task-input]", null, "评测任务"),
                    check("click", "[data-testid=add-task]", null, null),
                    check("count", "[data-testid=task-row]", "1", null),
                    check("click", "[data-testid=task-complete]", null, null),
                    check("click", "[data-testid=task-filter] [data-filter=done]", null, null),
                    check("count", "[data-testid=task-row][data-status=done]", "1", null),
                    check("fill", "[data-testid=task-input]", null, "未完成任务"),
                    check("click", "[data-testid=add-task]", null, null),
                    check("count", "[data-testid=task-row]", "1", null),
                    check("click", "[data-testid=task-filter] [data-filter=all]", null, null),
                    check("count", "[data-testid=task-row]", "2", null));
            case "B10" -> List.of(
                    check("fill", "[data-testid=signup-name]", null, "评测用户"),
                    check("fill", "[data-testid=signup-email]", null, "invalid"),
                    check("click", "[data-testid=signup-submit]", null, null),
                    check("text", "[data-testid=signup-result]", "请修正表单中的错误后再提交", null),
                    check("click", "[data-testid=signup-submit]", null, null),
                    check("text", "[data-testid=signup-result]", "请修正表单中的错误后再提交", null),
                    check("fill", "[data-testid=signup-email]", null, "test@example.invalid"),
                    check("click", "[data-testid=signup-submit]", null, null),
                    check("text", "[data-testid=signup-result]", "报名成功，评测用户！确认邮件将发送至 test@example.invalid", null));
            default -> throw new IllegalArgumentException("仅复查本轮三项固定产物");
        };
    }

    private EvaluationDataset.Check check(String action, String selector, String expected, String value) {
        return new EvaluationDataset.Check(action, selector, expected, value);
    }
}
