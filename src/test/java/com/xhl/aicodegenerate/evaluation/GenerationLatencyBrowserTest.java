package com.xhl.aicodegenerate.evaluation;

import com.sun.net.httpserver.HttpServer;
import com.xhl.aicodegenerate.config.CorsConfig;
import com.xhl.aicodegenerate.config.JsonConfig;
import com.xhl.aicodegenerate.constant.UserConstant;
import com.xhl.aicodegenerate.controller.AppController;
import com.xhl.aicodegenerate.controller.ChatHistoryController;
import com.xhl.aicodegenerate.controller.GenerationTaskController;
import com.xhl.aicodegenerate.controller.StaticResourceController;
import com.xhl.aicodegenerate.controller.UserController;
import com.xhl.aicodegenerate.entity.App;
import com.xhl.aicodegenerate.entity.GenerationTrace;
import com.xhl.aicodegenerate.exception.GlobalExceptionHandler;
import com.xhl.aicodegenerate.generation.GenerationTask;
import com.xhl.aicodegenerate.generation.TaskStatus;
import com.xhl.aicodegenerate.core.builder.VueProjectBuilder;
import com.xhl.aicodegenerate.observability.CreationRequestIdFilter;
import com.xhl.aicodegenerate.observability.TraceArtifacts;
import com.xhl.aicodegenerate.service.ChatHistoryService;
import com.xhl.aicodegenerate.service.ProjectDownloadService;
import com.xhl.aicodegenerate.service.UserService;
import com.xhl.aicodegenerate.service.impl.ProjectDownloadServiceImpl;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServer;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.ResourceHttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/** 真实页面点击到可用测量；默认固定模型，真实模式显式读取专用环境并受批次预算限制。 */
@EnabledIfSystemProperty(named = "generation.browser.measure", matches = "true")
class GenerationLatencyBrowserTest {
    private static final String API_BASE = System.getProperty("generation.browser.api-base", "http://127.0.0.1:18082/api");
    private static final Path FRONTEND = Path.of(System.getProperty("generation.browser.frontend.root", "ai-code-frontend/dist"));
    private static final Path OUTPUT = Path.of(System.getProperty("generation.browser.output", ".evidence/engineering-hardening-20261207/ui-latency"));
    private static final boolean WITH_KNOWLEDGE = Boolean.getBoolean("generation.browser.knowledge");
    private static final boolean LIVE = Boolean.getBoolean("generation.browser.live");
    private static EvaluationBudget measurementBudget;
    private static EvaluationRuntime activeRuntime;
    private static KnowledgeBrowserFixture activeKnowledge;
    private enum Failure { NONE, REJECT, LOST_RESPONSE }
    private static Failure submissionFailure = Failure.NONE;
    private static AtomicInteger submissionCalls;
    private static List<String> submittedIds;
    private static CountDownLatch currentEntered;
    private static CountDownLatch currentRelease;
    private enum StaleRead {
        DETAIL("GET", "/app/get/vo"), HISTORY("POST", "/chatHistory/app/list/page/vo");
        final String method;
        final String endpoint;
        StaleRead(String method, String endpoint) { this.method = method; this.endpoint = endpoint; }
    }
    private static StaleRead staleRead;
    private static CountDownLatch staleReadEntered;
    private static CountDownLatch staleReadRelease;
    private static AtomicInteger pageReadCalls;
    private static volatile boolean staleReadDelivered;
    @TempDir Path temporary;

    @Test @Timeout(value = 12, unit = TimeUnit.MINUTES)
    void measuresBrowserSubmissionToVerifiedInteractivePreview() throws Exception {
        submissionFailure = Failure.NONE; submissionCalls = null;
        assertTrue(API_BASE.matches("http://127\\.0\\.0\\.1:[0-9]+/api"));
        assertTrue(Files.isRegularFile(FRONTEND.resolve("index.html")), "必须先为独立 API 地址构建前端夹具");
        String jdbcUrl = System.getProperty("evaluation.test.mysql.url");
        assertNotNull(jdbcUrl, "必须显式指定独立评测 MySQL");
        assertTrue(jdbcUrl.startsWith("jdbc:mysql://127.0.0.1:"));
        var configuration = EvaluationDatabaseConfig.from(Map.of("EVAL_JDBC_URL", jdbcUrl,
                "EVAL_JDBC_USER", "root", "EVAL_JDBC_PASSWORD", ""));
        if (WITH_KNOWLEDGE) assertTrue(configuration.schema().startsWith("generation_evaluation_kbui_"), "知识矩阵必须使用另建的一次性专用库");
        var dataset = EvaluationDataset.load(Path.of("evaluation")).freeze(temporary.resolve("inputs"));
        var business = dataset.cases().stream().filter(sample -> "business".equals(sample.category())).toList();
        var candidates = LIVE ? business.stream().filter(sample -> "development".equals(sample.split())).toList() : business;
        String requested = System.getProperty("generation.browser.cases", "");
        Set<String> selected = requested.isBlank() ? candidates.stream().map(EvaluationDataset.Case::caseId).collect(java.util.stream.Collectors.toSet())
                : Set.copyOf(Arrays.asList(requested.split(",")));
        if (LIVE) {
            assertFalse(WITH_KNOWLEDGE, "S2 只运行已批准的知识关闭六样本");
            assertEquals(Set.of("B01", "B03", "B05", "B08", "B10", "B12"), selected);
        }
        assertFalse(selected.isEmpty());
        assertTrue(business.stream().map(EvaluationDataset.Case::caseId).toList().containsAll(selected), "只允许固定业务用例");
        Files.createDirectories(OUTPUT);
        var report = new LinkedHashMap<String, Object>();
        var measurements = new ArrayList<Map<String, Object>>();
        report.put("scope", LIVE ? "真实模型，从页面提交到成功版本预览可交互；单批次，不构成前后提速比较"
                : "受控模型下，从实际页面提交到已发布预览可交互；不是供应商实测或提速比较");
        report.put("mode", LIVE ? "live" : "fixture");
        report.put("source", EvaluationProvenance.source(Path.of(".")));
        report.put("environment", EvaluationProvenance.environment(Path.of(".")));
        report.put("frontendDigest", TraceArtifacts.digest(FRONTEND));
        report.put("datasetDigest", dataset.datasetDigest());
        report.put("assertionDigest", dataset.assertionDigest());
        report.put("selectedCases", business.stream().map(EvaluationDataset.Case::caseId).filter(selected::contains).toList());
        report.put("useKnowledge", WITH_KNOWLEDGE);
        report.put("limitations", List.of(LIVE ? "真实模型；素材和封面边界受控；无真实模型前后配对基线" : "固定模型与素材；不含真实供应商质量及等待", "会话为本地 Tomcat 会话；未启用生产 Redis Session 与 AOP 限流",
                "每个场景一次，不能据此估计稳定 P95 或整体提速", WITH_KNOWLEDGE
                        ? "已发布资料与向量／查询模型返回受控；真实知识存储、检索选择、来源接口、构建与浏览器执行；不证明真实语义相关性"
                        : "知识库关闭；知识开启组合另行显式运行"));
        report.put("measurements", measurements);
        long maxCalls = LIVE ? Long.getLong("generation.browser.max-model-calls", 0L) : 200;
        long seconds = LIVE ? Long.getLong("generation.browser.deadline-seconds", 0L) : 300;
        if (LIVE) {
            assertTrue(maxCalls > 0 && maxCalls <= 24); assertTrue(seconds > 0 && seconds <= 600);
            for (var sample : candidates) {
                var pending = new LinkedHashMap<String, Object>();
                pending.put("caseId", sample.caseId()); pending.put("generationMode", sample.generationMode());
                pending.put("codeGenType", sample.codeGenType()); pending.put("operation", sample.operation());
                pending.put("status", "NOT_EXECUTED"); measurements.add(pending);
            }
        }
        var budget = new EvaluationBudget(maxCalls, Duration.ofSeconds(seconds)); measurementBudget = budget;
        report.put("maximumModelCalls", maxCalls); report.put("deadlineSeconds", seconds);
        writeReport(report, false);
        try (var live = LIVE ? new LiveBrowserModels(System.getenv(), budget) : null;
             var database = EvaluationDatabase.open(configuration, Path.of("."))) {
            if (live != null) report.put("models", live.metadata());
            if (WITH_KNOWLEDGE) {
                Path migration = Path.of("sql/migrations/20261107_private_knowledge.sql");
                var jdbc = new org.springframework.jdbc.core.JdbcTemplate(database.dataSource());
                var statements = Arrays.stream(Files.readString(migration).split(";")).filter(sql -> !sql.isBlank()).toList();
                assertEquals(6, statements.size());
                for (String statement : statements) jdbc.execute(statement);
                report.put("knowledgeMigrationDigest", EvaluationReport.fileDigest(migration));
            }
            for (var sample : business) {
                if (!selected.contains(sample.caseId())) continue;
                if (LIVE) {
                    try { budget.checkActive(); } catch (EvaluationBudget.Exhausted stopped) { continue; }
                }
                var row = LIVE ? measurements.stream().filter(value -> sample.caseId().equals(value.get("caseId"))).findFirst().orElseThrow()
                        : new LinkedHashMap<String, Object>();
                long callsBefore = budget.modelCalls();
                var knowledge = WITH_KNOWLEDGE ? new KnowledgeBrowserFixture(database.dataSource(), sample.caseId()) : null;
                var models = live != null ? live.models() : new EvaluationFixtureModels(sample, dataset.fixture(sample)).models(budget);
                try (var runtime = EvaluationRuntime.open(database.dataSource(), temporary.resolve(sample.caseId()),
                        knowledge == null ? models : knowledge.models(models), LIVE ? budget.remaining() : Duration.ofMinutes(1), false)) {
                    activeRuntime = runtime; activeKnowledge = knowledge;
                    ApplicationContext parent = (ApplicationContext) ReflectionTestUtils.getField(runtime, "context");
                    assertNotNull(parent);
                    if (knowledge != null) knowledge.install(runtime, parent, budget);
                    runtime.user().setUserAvatar("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='1' height='1'/%3E");
                    assertTrue(parent.getBean(UserService.class).updateById(runtime.user()));
                    App initial = "modify".equals(sample.operation()) ? prepareInitial(runtime, parent, dataset, sample) : null;
                    WebServer backend = startBackend(parent);
                    try (var frontend = startFrontend()) {
                        WebDriver browser = browser();
                        try {
                            browser.get(API_BASE + "/fixture/login");
                            String location = initial == null ? "/" : "/app/chat/" + initial.getId();
                            browser.get(frontend.origin() + location);
                            if (initial == null) {
                                ((JavascriptExecutor) browser).executeScript("localStorage.setItem('ai-code-new-app-mode',arguments[0])", sample.generationMode());
                                browser.navigate().refresh();
                            }
                            var wait = new WebDriverWait(browser, Duration.ofSeconds(45)).pollingEvery(Duration.ofMillis(20));
                            String input = initial == null ? "textarea[aria-label='描述你想创建的应用']" : "textarea[aria-label='向 AI 描述修改或新需求']";
                            WebElement textarea = wait.until(driver -> driver.findElements(By.cssSelector(input)).stream().filter(WebElement::isDisplayed).findFirst().orElse(null));
                            textarea.sendKeys(sample.prompt());
                            if (WITH_KNOWLEDGE) {
                                WebElement choice = browser.findElement(By.cssSelector(".knowledge-switch input"));
                                assertFalse(choice.isSelected()); choice.click(); assertTrue(choice.isSelected());
                            }
                            String action = initial == null ? "button[aria-label='开始生成']" : "button[aria-label='发送消息']";
                            WebElement submit = wait.until(driver -> driver.findElements(By.cssSelector(action)).stream()
                                    .filter(WebElement::isEnabled).filter(WebElement::isDisplayed).findFirst().orElse(null));
                            submit(browser, submit);
                            if (WITH_KNOWLEDGE) {
                                wait.until(driver -> URI.create(driver.getCurrentUrl()).getPath().startsWith("/app/chat/"));
                                Long submittedApp = Long.parseLong(browser.getCurrentUrl().substring(browser.getCurrentUrl().lastIndexOf('/') + 1));
                                GenerationTask terminal = wait.until(driver -> {
                                    GenerationTask value = runtime.tasks().current(submittedApp, runtime.user());
                                    return value != null && Set.of(TaskStatus.SUCCEEDED, TaskStatus.FAILED, TaskStatus.CANCELLED,
                                            TaskStatus.TIMED_OUT, TaskStatus.INTERRUPTED).contains(value.getStatus()) ? value : null;
                                });
                                assertEquals(TaskStatus.SUCCEEDED, terminal.getStatus(), terminal.getMessage());
                            }
                            Map<String, Object> ready = awaitPreview(browser, "vue_project".equals(sample.codeGenType()), budget);
                            if (LIVE) row.putAll(ready);
                            Long appId = Long.parseLong(browser.getCurrentUrl().substring(browser.getCurrentUrl().lastIndexOf('/') + 1));
                            App app = runtime.apps().getById(appId);
                            assertEquals(sample.generationMode(), app.getGenerationMode());
                            assertEquals(sample.codeGenType(), app.getCodeGenType());
                            GenerationTask task = runtime.tasks().current(appId, runtime.user());
                            assertEquals(TaskStatus.SUCCEEDED, task.getStatus(), task.getMessage());
                            assertEquals(WITH_KNOWLEDGE, Boolean.TRUE.equals(task.getUseKnowledge()));
                            assertTrue(ready.get("previewPath").toString().contains("v_" + task.getId() + "_"));
                            assertTrue(((Number) ready.get("readyMs")).doubleValue() > 0);
                            assertEquals(1, ((Number) ready.get("taskRequestCount")).intValue(), "正常提交只发送一次任务创建请求");
                            if (initial == null && Boolean.getBoolean("generation.browser.require-overlap")) {
                                assertTrue(((Number) ready.get("taskRequestStartMs")).doubleValue() < ((Number) ready.get("routeMs")).doubleValue(),
                                        "首次任务应与消失动画并行，不能等待工作台导航后才提交：" + ready);
                            }
                            browser.switchTo().frame(browser.findElement(By.cssSelector("iframe.preview-frame")));
                            var checks = new ArrayList<EvaluationBrowser.Step>();
                            if (LIVE) row.put("businessChecks", checks);
                            var verifier = new EvaluationBrowser(Duration.ofSeconds(5));
                            for (var check : dataset.assertions(sample).checks()) {
                                var result = verifier.execute(browser, check, checks.size() + 1, budget);
                                checks.add(result);
                                assertEquals(EvaluationBrowser.Status.PASS, result.status(), sample.caseId() + ": " + result);
                            }
                            browser.switchTo().defaultContent();
                            GenerationTrace trace = awaitTrace(runtime, () -> runtime.traces().byTask(task.getId()));
                            assertEquals("SUCCEEDED", trace.getExecutionStatus());
                            assertEquals("COMPLETE", trace.getRecordingStatus());
                            row.put("caseId", sample.caseId()); row.put("generationMode", sample.generationMode());
                            row.put("codeGenType", sample.codeGenType()); row.put("operation", sample.operation());
                            row.putAll(ready); row.put("taskDurationMs", trace.getDurationMs()); row.put("browserVersion", ((ChromeDriver) browser).getCapabilities().getBrowserVersion());
                            row.put("businessChecks", checks); row.put("artifactDigest", TraceArtifacts.digest(runtime.workspace().published(appId, sample.codeGenType())));
                            if (knowledge != null) {
                                row.put("knowledge", knowledge.verify(runtime, task));
                                browser.findElement(By.cssSelector("button.references-toggle")).click();
                                WebElement reference = wait.until(driver -> driver.findElements(By.cssSelector(".reference-list button")).stream()
                                        .filter(element -> element.getText().contains("资料已提供给生成模型")).findFirst().orElse(null));
                                reference.click();
                                wait.until(driver -> driver.findElements(By.cssSelector(".reference-detail pre")).stream()
                                        .anyMatch(element -> element.getText().equals(knowledge.text())));
                                row.put("knowledgeReferenceVisible", true);
                            }
                            row.put("status", "PASS"); if (!LIVE) measurements.add(row);
                            Files.write(OUTPUT.resolve(sample.caseId() + ".png"), ((TakesScreenshot) browser).getScreenshotAs(OutputType.BYTES));
                            writeReport(report, !LIVE && measurements.size() == selected.size());
                        } catch (Exception | AssertionError error) {
                            browser.switchTo().defaultContent();
                            Files.writeString(OUTPUT.resolve(sample.caseId() + "-page.html"), browser.getPageSource());
                            Files.writeString(OUTPUT.resolve(sample.caseId() + "-console.log"), browser.manage().logs().get("browser").getAll().toString());
                            if (LIVE) {
                                Files.write(OUTPUT.resolve(sample.caseId() + "-failed.png"), ((TakesScreenshot) browser).getScreenshotAs(OutputType.BYTES));
                                row.put("failedAfterMs", ((JavascriptExecutor) browser).executeScript("return window.__generationSubmissionStart ? performance.now()-window.__generationSubmissionStart : null"));
                                row.put("status", budget.stopReason() == null ? "FAIL" : "STOPPED");
                                row.put("errorClass", error.getClass().getSimpleName());
                            }
                            writeReport(report, false);
                            if (!LIVE) throw error;
                        } finally { browser.quit(); }
                    } finally { backend.stop(); }
                    if (LIVE) {
                        try { captureLiveEvidence(runtime, database.dataSource(), sample, row); }
                        catch (Exception error) { row.put("status", "ERROR"); row.put("evidenceErrorClass", error.getClass().getSimpleName()); budget.requestStop(); }
                    }
                    if (LIVE) row.put("wireModelCalls", budget.modelCalls() - callsBefore);
                } finally { activeRuntime = null; activeKnowledge = null; }
                if (LIVE) writeReport(report, false);
            }
        } finally {
            if (LIVE) writeReport(report, measurements.stream().noneMatch(row -> "NOT_EXECUTED".equals(row.get("status"))));
        }
        assertEquals(selected.size(), measurements.size());
        if (LIVE) assertTrue(measurements.stream().allMatch(row -> "PASS".equals(row.get("status"))), "真实六样本报告已保留，存在失败或未执行");
    }

    @Test @Timeout(90)
    void knownRejectionIsDisplayedOnceAndManualRetryUsesANewIntent() throws Exception {
        checkSubmissionRecovery(Failure.REJECT, false);
    }

    @Test @Timeout(90)
    void knownRejectionSurvivesNavigationBeforeCurrentReturns() throws Exception {
        currentEntered = new CountDownLatch(1); currentRelease = new CountDownLatch(1);
        try { checkSubmissionRecovery(Failure.REJECT, false); }
        finally { currentRelease.countDown(); currentEntered = null; currentRelease = null; }
    }

    @Test @Timeout(90)
    void lostResponseRecoversAcceptedTaskWithoutSubmittingAgain() throws Exception {
        checkSubmissionRecovery(Failure.LOST_RESPONSE, false);
    }

    @Test @Timeout(90)
    void deniedBrowserStorageStillKeepsOneSubmissionWithinThePageSession() throws Exception {
        checkSubmissionRecovery(Failure.NONE, true);
    }

    @ParameterizedTest @EnumSource(StaleRead.class) @Timeout(90)
    void latePageResponseCannotOverwriteTheNextVisitToTheSameApp(StaleRead read) throws Exception {
        staleRead = read; staleReadEntered = new CountDownLatch(1); staleReadRelease = new CountDownLatch(1);
        pageReadCalls = new AtomicInteger(); staleReadDelivered = false;
        try { checkSubmissionRecovery(Failure.NONE, false); }
        finally {
            staleReadRelease.countDown(); staleRead = null; staleReadEntered = null; staleReadRelease = null; pageReadCalls = null;
        }
    }

    private void checkSubmissionRecovery(Failure failure, boolean deniedStorage) throws Exception {
        org.junit.jupiter.api.Assumptions.assumeFalse(WITH_KNOWLEDGE || LIVE, "恢复检查使用原受控知识关闭夹具");
        String url = System.getProperty("evaluation.test.mysql.url"); assertNotNull(url);
        assertTrue(url.startsWith("jdbc:mysql://127.0.0.1:"));
        var configuration = EvaluationDatabaseConfig.from(Map.of("EVAL_JDBC_URL", url, "EVAL_JDBC_USER", "root", "EVAL_JDBC_PASSWORD", ""));
        var dataset = EvaluationDataset.load(Path.of("evaluation")).freeze(temporary.resolve("recovery-inputs"));
        var sample = dataset.cases().stream().filter(item -> "B01".equals(item.caseId())).findFirst().orElseThrow();
        var budget = new EvaluationBudget(20, Duration.ofMinutes(1));
        submissionFailure = failure; submissionCalls = new AtomicInteger(); submittedIds = new CopyOnWriteArrayList<>();
        try (var database = EvaluationDatabase.open(configuration, Path.of("."));
             var runtime = EvaluationRuntime.open(database.dataSource(), temporary.resolve("recovery-runtime"),
                     new EvaluationFixtureModels(sample, dataset.fixture(sample)).models(budget), Duration.ofSeconds(30), false)) {
            activeRuntime = runtime;
            var parent = (ApplicationContext) ReflectionTestUtils.getField(runtime, "context"); assertNotNull(parent);
            runtime.user().setUserAvatar("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='1' height='1'/%3E");
            assertTrue(parent.getBean(UserService.class).updateById(runtime.user()));
            WebServer backend = startBackend(parent);
            try (var frontend = startFrontend()) {
                WebDriver browser = browser();
                try {
                    browser.get(API_BASE + "/fixture/login"); browser.get(frontend.origin() + "/");
                    var wait = new WebDriverWait(browser, Duration.ofSeconds(20)).pollingEvery(Duration.ofMillis(50));
                    var input = wait.until(driver -> driver.findElements(By.cssSelector("textarea[aria-label='描述你想创建的应用']"))
                            .stream().filter(WebElement::isDisplayed).findFirst().orElse(null));
                    if (deniedStorage) ((JavascriptExecutor) browser).executeScript("Object.defineProperty(window,'localStorage',{configurable:true,get(){throw new Error('受控存储不可用')}})");
                    input.sendKeys(sample.prompt());
                    var button = wait.until(driver -> driver.findElements(By.cssSelector("button[aria-label='开始生成']"))
                            .stream().filter(WebElement::isEnabled).findFirst().orElse(null));
                    submit(browser, button);
                    if (currentEntered != null) {
                        assertTrue(currentEntered.await(20, TimeUnit.SECONDS), "工作台应已发起 current 查询");
                        String route = URI.create(browser.getCurrentUrl()).getPath();
                        ((JavascriptExecutor) browser).executeScript("document.querySelector('#app').__vue_app__.config.globalProperties.$router.push('/')");
                        wait.until(driver -> URI.create(driver.getCurrentUrl()).getPath().equals("/"));
                        currentRelease.countDown();
                        ((JavascriptExecutor) browser).executeScript("document.querySelector('#app').__vue_app__.config.globalProperties.$router.push(arguments[0])", route);
                    }
                    if (staleRead != null) checkLatePageResponse(browser, wait, runtime, parent, budget);
                    if (failure == Failure.REJECT) {
                        wait.until(driver -> driver.findElement(By.tagName("body")).getText().contains("受控首次提交被拒绝"));
                        assertEquals(1, submissionCalls.get(), "明确拒绝不能在导航后自动再提交");
                        Long appId = Long.parseLong(browser.getCurrentUrl().substring(browser.getCurrentUrl().lastIndexOf('/') + 1));
                        assertNull(runtime.tasks().current(appId, runtime.user()));
                        assertNull(((JavascriptExecutor) browser).executeScript("return localStorage.getItem(arguments[0])", "generation:pending:" + appId));
                        var retry = browser.findElement(By.cssSelector("button.error-retry-btn"));
                        submit(browser, retry);
                    }
                    awaitPreview(browser, false, budget);
                    assertEquals(failure == Failure.REJECT ? 2 : 1, submissionCalls.get());
                    assertEquals(submissionCalls.get(), submittedIds.size());
                    if (failure == Failure.REJECT) assertNotEquals(submittedIds.get(0), submittedIds.get(1));
                    Long appId = Long.parseLong(browser.getCurrentUrl().substring(browser.getCurrentUrl().lastIndexOf('/') + 1));
                    var task = runtime.tasks().current(appId, runtime.user());
                    assertEquals(TaskStatus.SUCCEEDED, task.getStatus());
                    assertEquals(submittedIds.getLast(), task.getClientRequestId());
                    Path evidence = recoveryEvidence(failure, deniedStorage); Files.createDirectories(evidence);
                    Files.write(evidence.resolve("page.png"), ((TakesScreenshot) browser).getScreenshotAs(OutputType.BYTES));
                    Files.writeString(evidence.resolve("result.json"), EvaluationReport.JSON.writeValueAsString(Map.of("failure", failure,
                            "storageDenied", deniedStorage, "submissionCalls", submissionCalls.get(), "submittedIds", submittedIds, "taskId", task.getId(), "status", "PASS")));
                } catch (Exception | AssertionError error) {
                    Path evidence = recoveryEvidence(failure, deniedStorage); Files.createDirectories(evidence);
                    Files.writeString(evidence.resolve("page.html"), browser.getPageSource());
                    Files.writeString(evidence.resolve("console.log"), browser.manage().logs().get("browser").getAll().toString());
                    throw error;
                } finally { browser.quit(); }
            } finally { backend.stop(); }
        } finally { activeRuntime = null; submissionFailure = Failure.NONE; submissionCalls = null; submittedIds = null; }
    }

    private Path recoveryEvidence(Failure failure, boolean deniedStorage) {
        return OUTPUT.resolve("recovery-" + failure + (deniedStorage ? "-storage" : "") + (currentEntered != null ? "-navigation" : "")
                + (staleRead != null ? "-late-" + staleRead : ""));
    }

    private void checkLatePageResponse(WebDriver browser, org.openqa.selenium.support.ui.FluentWait<WebDriver> wait, EvaluationRuntime runtime,
                                       ApplicationContext parent, EvaluationBudget budget) throws Exception {
        assertTrue(staleReadEntered.await(20, TimeUnit.SECONDS), "应已取得并暂存首次页面响应");
        String originalRoute = URI.create(browser.getCurrentUrl()).getPath();
        Long appId = Long.parseLong(originalRoute.substring(originalRoute.lastIndexOf('/') + 1));
        App app = runtime.apps().getById(appId); app.setAppName("返回后的最新应用名"); assertTrue(runtime.apps().updateById(app));
        var history = parent.getBean(ChatHistoryService.class);
        history.saveMessage(appId, runtime.user().getId(), "返回前新增需求", "user");
        history.saveMessage(appId, runtime.user().getId(), "返回后的最新历史回复", "ai");
        App other = App.builder().appName("另一个应用").userId(runtime.user().getId()).initPrompt("已存在的另一个应用")
                .codeGenType("html").generationMode("standard").build();
        assertTrue(runtime.apps().save(other));
        history.saveMessage(other.getId(), runtime.user().getId(), "已存在的另一个应用", "user");
        history.saveMessage(other.getId(), runtime.user().getId(), "已有回复", "ai");
        ((JavascriptExecutor) browser).executeScript("window.__staleReadNavigationStart=performance.now();document.querySelector('#app').__vue_app__.config.globalProperties.$router.push(arguments[0])", "/app/chat/" + other.getId());
        wait.until(driver -> driver.findElement(By.cssSelector("h1.app-name")).getText().equals("另一个应用"));
        ((JavascriptExecutor) browser).executeScript("document.querySelector('#app').__vue_app__.config.globalProperties.$router.push(arguments[0])", originalRoute);
        wait.until(driver -> driver.findElement(By.cssSelector("h1.app-name")).getText().equals("返回后的最新应用名")
                && driver.findElement(By.tagName("body")).getText().contains("返回后的最新历史回复"));
        awaitPreview(browser, false, budget);
        wait.until(driver -> ((Number) ((JavascriptExecutor) driver).executeScript("return performance.getEntriesByType('resource').filter(e=>new URL(e.name).pathname===arguments[0]).length", "/api" + staleRead.endpoint)).intValue() >= pageReadCalls.get() - 1);
        staleReadRelease.countDown();
        wait.until(driver -> Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("return performance.getEntriesByType('resource').some(e=>new URL(e.name).pathname===arguments[0] && e.startTime<window.__staleReadNavigationStart)", "/api" + staleRead.endpoint)));
        assertTrue(staleReadDelivered, "旧响应必须正常交付，不能由夹具超时假装已被忽略");
        ((JavascriptExecutor) browser).executeAsyncScript("const done=arguments[arguments.length-1];requestAnimationFrame(()=>requestAnimationFrame(done))");
        assertEquals("返回后的最新应用名", browser.findElement(By.cssSelector("h1.app-name")).getText(), "旧详情不能覆盖新访问的应用信息");
        assertTrue(browser.findElement(By.tagName("body")).getText().contains("返回后的最新历史回复"), "旧历史不能覆盖返回后加载的新消息");
    }

    private void submit(WebDriver browser, WebElement button) {
        ((JavascriptExecutor) browser).executeScript("""
            performance.clearResourceTimings();
            const original=history.pushState.bind(history);
            history.pushState=(...args)=>{
              if(new URL(String(args[2]),location.href).pathname.startsWith('/app/chat/')) window.__generationRouteMs=performance.now();
              return original(...args);
            };
            window.__generationSubmissionStart=performance.now();arguments[0].click();
            """, button);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> awaitPreview(WebDriver browser, boolean vue, EvaluationBudget budget) {
        return (Map<String, Object>) new WebDriverWait(browser, LIVE ? budget.remaining() : Duration.ofSeconds(45)).pollingEvery(Duration.ofMillis(LIVE ? 50 : 20)).until(driver -> {
            budget.checkActive();
            if (LIVE && (!driver.findElements(By.cssSelector(".creation-diagnostic,button.error-retry-btn")).isEmpty()))
                throw new AssertionError("页面报告创建或生成失败");
            return ((JavascriptExecutor) driver).executeScript("""
                const f=document.querySelector('iframe.preview-frame');
                if(!f || !f.contentDocument || !f.contentWindow.location.pathname.startsWith('/api/static/v_')) return null;
                const d=f.contentDocument;
                if(d.readyState!=='complete' || !d.body || !d.body.children.length) return null;
                if(arguments[0] && !(d.querySelector('#app')?.__vue_app__)) return null;
                const starts=performance.getEntriesByType('resource').filter(e=>new URL(e.name).pathname==='/api/app/generation/tasks');
                return {readyMs:performance.now()-window.__generationSubmissionStart,previewPath:f.contentWindow.location.pathname,
                  taskRequestCount:starts.length,taskRequestStartMs:starts[0]?.startTime-window.__generationSubmissionStart,
                  routeMs:window.__generationRouteMs?window.__generationRouteMs-window.__generationSubmissionStart:null};
                """, vue);
        });
    }

    private App prepareInitial(EvaluationRuntime runtime, ApplicationContext context, EvaluationDataset dataset, EvaluationDataset.Case sample) throws IOException {
        var app = App.builder().appName("修改前应用").userId(runtime.user().getId()).initPrompt(sample.initialPrompt())
                .codeGenType(sample.codeGenType()).generationMode(sample.generationMode()).build();
        assertTrue(runtime.apps().save(app));
        Path initial = dataset.initialArtifact(sample);
        Path destination = runtime.workspace().published(app.getId(), sample.codeGenType());
        try (var paths = Files.walk(initial)) {
            for (Path file : paths.toList()) {
                Path target = destination.resolve(initial.relativize(file));
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) Files.createDirectories(target);
                else Files.write(target, Files.readAllBytes(file));
            }
        }
        if ("vue_project".equals(sample.codeGenType())) assertTrue(context.getBean(VueProjectBuilder.class).buildDetailed(destination, null).success());
        var history = context.getBean(ChatHistoryService.class);
        history.saveMessage(app.getId(), runtime.user().getId(), sample.initialPrompt(), "user");
        history.saveMessage(app.getId(), runtime.user().getId(), "生成已完成，交付检查通过。", "ai");
        return app;
    }

    private GenerationTrace awaitTrace(EvaluationRuntime runtime, Supplier<GenerationTrace> query) throws InterruptedException {
        long end = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        GenerationTrace trace;
        do {
            runtime.recorder().awaitIdle(Duration.ofMillis(50)); trace = query.get();
            if (trace != null && !"RUNNING".equals(trace.getExecutionStatus()) && !"COLLECTING".equals(trace.getRecordingStatus())) return trace;
            TimeUnit.MILLISECONDS.sleep(20);
        } while (System.nanoTime() < end);
        fail("生成追踪未完整保存"); return null;
    }

    private void writeReport(Map<String, Object> report, boolean complete) throws IOException {
        report.put("complete", complete);
        if (measurementBudget != null) {
            report.put("wireModelCalls", measurementBudget.modelCalls());
            report.put("stopReason", measurementBudget.stopReason());
        }
        Files.writeString(OUTPUT.resolve("report.json"), EvaluationReport.JSON.writerWithDefaultPrettyPrinter().writeValueAsString(report));
    }

    private void captureLiveEvidence(EvaluationRuntime runtime, javax.sql.DataSource dataSource, EvaluationDataset.Case sample,
                                     Map<String, Object> row) throws Exception {
        var jdbc = new org.springframework.jdbc.core.JdbcTemplate(dataSource);
        var apps = jdbc.queryForList("SELECT id FROM app WHERE userId=?", Long.class, runtime.user().getId());
        if (!apps.isEmpty()) {
            var task = runtime.tasks().current(apps.getFirst(), runtime.user());
            if (task != null && !task.getStatus().terminal()) {
                runtime.tasks().stop(task.getId(), runtime.user());
                long end = System.nanoTime() + Duration.ofSeconds(10).toNanos();
                while (!task.getStatus().terminal() && System.nanoTime() < end) {
                    TimeUnit.MILLISECONDS.sleep(50); task = runtime.tasks().get(task.getId(), runtime.user());
                }
            }
            if (task != null) {
                row.put("generationOutcome", task.getStatus()); row.put("taskId", task.getId());
                Path source = runtime.workspace().taskRoot(task.getAppId(), task.getId());
                if (task.getStatus().terminal() && Files.isDirectory(source)) {
                    var artifact = EvaluationArtifacts.freeze(source, OUTPUT.resolve("artifacts").resolve(sample.caseId()));
                    row.put("artifactDigest", artifact.digest());
                }
            }
        }
        runtime.recorder().awaitIdle(Duration.ofSeconds(3));
        var traces = new ArrayList<Map<String, Object>>();
        for (String id : jdbc.queryForList("SELECT trace_id FROM generation_trace WHERE user_id=? ORDER BY started_at,trace_id", String.class, runtime.user().getId())) {
            var root = runtime.traces().find(id); var steps = new ArrayList<com.xhl.aicodegenerate.entity.GenerationTraceStep>();
            long cursor = 0;
            while (steps.size() < 10_000) {
                var page = runtime.steps().list(id, cursor, 200); steps.addAll(page);
                if (page.size() < 200) break; cursor = page.getLast().getStepNo();
            }
            traces.add(Map.of("root", root, "steps", steps));
        }
        Files.writeString(OUTPUT.resolve(sample.caseId() + "-traces.json"), EvaluationReport.JSON.writerWithDefaultPrettyPrinter().writeValueAsString(traces));
        row.put("traceEvidence", sample.caseId() + "-traces.json");
    }

    private WebDriver browser() {
        var options = new ChromeOptions();
        options.addArguments("--headless=new", "--no-sandbox", "--disable-dev-shm-usage", "--window-size=1280,800");
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        Path chrome = Path.of("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
        if (Files.isRegularFile(chrome)) options.setBinary(chrome.toFile());
        return new ChromeDriver(options);
    }

    private WebServer startBackend(ApplicationContext parent) throws Exception {
        var factory = new TomcatServletWebServerFactory(URI.create(API_BASE).getPort());
        factory.setAddress(InetAddress.getByName("127.0.0.1")); factory.setContextPath("/api");
        var server = factory.getWebServer(servlet -> {
            var context = new AnnotationConfigWebApplicationContext(); context.setParent(parent); context.register(WebConfig.class);
            KnowledgeBrowserFixture knowledge = activeKnowledge;
            if (knowledge != null) context.addBeanFactoryPostProcessor(beanFactory -> beanFactory.registerSingleton("knowledgeController", knowledge.controller(parent)));
            var dispatcher = servlet.addServlet("dispatcher", new DispatcherServlet(context));
            dispatcher.setAsyncSupported(true); dispatcher.setLoadOnStartup(1); dispatcher.addMapping("/");
            var requestId = servlet.addFilter("requestId", new CreationRequestIdFilter());
            requestId.setAsyncSupported(true); requestId.addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST), false, "/*");
            var failures = servlet.addFilter("submissionFailure", (request, response, chain) -> {
                var input = (HttpServletRequest) request;
                var output = (HttpServletResponse) response;
                if (staleRead != null && staleRead.method.equals(input.getMethod()) && input.getRequestURI().equals("/api" + staleRead.endpoint)
                        && pageReadCalls.getAndIncrement() == 0) {
                    var cached = new ContentCachingResponseWrapper(output);
                    chain.doFilter(request, cached);
                    output.setHeader("Cache-Control", "no-store"); output.flushBuffer();
                    var release = staleReadRelease; staleReadEntered.countDown();
                    try {
                        if (!release.await(25, TimeUnit.SECONDS)) throw new IOException("受控旧页面响应未释放");
                    } catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new IOException(error); }
                    cached.copyBodyToResponse(); staleReadDelivered = true; return;
                }
                if (currentEntered != null && "GET".equals(input.getMethod()) && input.getRequestURI().endsWith("/app/generation/tasks/current")) {
                    var release = currentRelease;
                    currentEntered.countDown();
                    try {
                        if (!release.await(25, TimeUnit.SECONDS)) throw new IOException("受控 current 查询未释放");
                    } catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new IOException(error); }
                }
                if (submissionCalls == null || !"POST".equals(input.getMethod()) || !input.getRequestURI().endsWith("/app/generation/tasks")) {
                    chain.doFilter(request, response); return;
                }
                boolean first = submissionCalls.getAndIncrement() == 0;
                if (first && submissionFailure == Failure.REJECT) {
                    submittedIds.add(EvaluationReport.JSON.readTree(input.getInputStream()).get("clientRequestId").asText());
                    output.setHeader("Access-Control-Allow-Origin", input.getHeader("Origin"));
                    output.setHeader("Access-Control-Allow-Credentials", "true");
                    output.setContentType("application/json;charset=UTF-8");
                    output.getWriter().write("{\"code\":40000,\"message\":\"受控首次提交被拒绝\"}"); return;
                }
                var cachedInput = new ContentCachingRequestWrapper(input);
                if (first && submissionFailure == Failure.LOST_RESPONSE) {
                    var cachedOutput = new ContentCachingResponseWrapper(output);
                    chain.doFilter(cachedInput, cachedOutput);
                    submittedIds.add(EvaluationReport.JSON.readTree(cachedInput.getContentAsByteArray()).get("clientRequestId").asText());
                    byte[] failed = "{\"code\":50000,\"message\":\"受控响应丢失\"}".getBytes(StandardCharsets.UTF_8);
                    output.setStatus(503); output.setContentType("application/json;charset=UTF-8"); output.setContentLength(failed.length);
                    output.getOutputStream().write(failed);
                } else {
                    chain.doFilter(cachedInput, output);
                    submittedIds.add(EvaluationReport.JSON.readTree(cachedInput.getContentAsByteArray()).get("clientRequestId").asText());
                }
            });
            failures.setAsyncSupported(true); failures.addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST), false, "/*");
        });
        server.start(); return server;
    }

    private Frontend startFrontend() throws IOException {
        Path root = FRONTEND.toRealPath();
        HttpClient proxy = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); server.setExecutor(workers);
        server.createContext("/api/static/", exchange -> {
            try {
                URI target = URI.create(API_BASE.substring(0, API_BASE.length() - 4) + exchange.getRequestURI());
                var response = proxy.send(HttpRequest.newBuilder(target).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                try (var body = response.body()) {
                    for (String header : List.of("Content-Type", "Location", "Cache-Control")) response.headers().firstValue(header).ifPresent(value -> exchange.getResponseHeaders().set(header, value));
                    exchange.sendResponseHeaders(response.statusCode(), response.statusCode() >= 300 ? -1 : 0);
                    if (response.statusCode() < 300) body.transferTo(exchange.getResponseBody());
                }
            } catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            finally { exchange.close(); }
        });
        server.createContext("/", exchange -> {
            try {
                Path file = root.resolve(exchange.getRequestURI().getPath().substring(1)).normalize();
                if (!file.startsWith(root)) { exchange.sendResponseHeaders(404, -1); return; }
                if (!Files.isRegularFile(file)) file = root.resolve("index.html");
                String name = file.getFileName().toString();
                String type = name.endsWith(".js") ? "application/javascript" : name.endsWith(".css") ? "text/css"
                        : name.endsWith(".svg") ? "image/svg+xml" : name.endsWith(".woff2") ? "font/woff2" : "text/html";
                exchange.getResponseHeaders().set("Content-Type", type + ";charset=UTF-8");
                exchange.sendResponseHeaders(200, Files.size(file)); Files.copy(file, exchange.getResponseBody());
            } finally { exchange.close(); }
        });
        server.start(); return new Frontend(server, workers, proxy);
    }

    private record Frontend(HttpServer server, ExecutorService workers, HttpClient proxy) implements AutoCloseable {
        String origin() { return "http://127.0.0.1:" + server.getAddress().getPort(); }
        @Override public void close() { server.stop(0); workers.shutdownNow(); proxy.close(); }
    }

    @TestConfiguration(proxyBeanMethods = false) @EnableWebMvc
    @Import({CorsConfig.class, AppController.class, UserController.class, ChatHistoryController.class,
            GenerationTaskController.class, StaticResourceController.class, GlobalExceptionHandler.class, SessionFixture.class})
    static class WebConfig implements WebMvcConfigurer {
        @Bean RestClient.Builder restClient() { return RestClient.builder(); }
        @Bean ProjectDownloadService downloads() { return new ProjectDownloadServiceImpl(); }
        @Override public void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
            converters.add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
            converters.add(new ResourceHttpMessageConverter());
            var mapper = new JsonConfig().jacksonObjectMapper(new Jackson2ObjectMapperBuilder());
            mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
            converters.add(new MappingJackson2HttpMessageConverter(mapper));
        }
    }

    @TestComponent @RestController static class SessionFixture {
        @GetMapping("/fixture/login") String login(HttpServletRequest request) {
            request.getSession().setAttribute(UserConstant.USER_LOGIN_STATE, activeRuntime.user());
            return "受控会话已建立";
        }
    }
}
