package com.xhl.aicodegenerate.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.xhl.aicodegenerate.ai.AiCodeGenTypeRoutingService;
import com.xhl.aicodegenerate.ai.AppChatMemoryId;
import com.xhl.aicodegenerate.ai.tools.ToolManager;
import com.xhl.aicodegenerate.constant.AppConstant;
import com.xhl.aicodegenerate.core.AiCodeGeneratorFacade;
import com.xhl.aicodegenerate.core.handler.StreamHandlerExecutor;
import com.xhl.aicodegenerate.entity.App;
import com.xhl.aicodegenerate.entity.User;
import com.xhl.aicodegenerate.exception.BusinessException;
import com.xhl.aicodegenerate.exception.ErrorCode;
import com.xhl.aicodegenerate.exception.ThrowUtils;
import com.xhl.aicodegenerate.mapper.AppMapper;
import com.xhl.aicodegenerate.langgraph4j.CodeGenWorkflow;
import com.xhl.aicodegenerate.model.dto.app.AppAddRequest;
import com.xhl.aicodegenerate.model.dto.app.AppQueryRequest;
import com.xhl.aicodegenerate.model.enums.CodeGenTypeEnum;
import com.xhl.aicodegenerate.model.enums.GenerationModeEnum;
import com.xhl.aicodegenerate.model.vo.AppVO;
import com.xhl.aicodegenerate.model.vo.UserVO;
import com.xhl.aicodegenerate.service.AppService;
import com.xhl.aicodegenerate.service.ChatHistoryService;
import com.xhl.aicodegenerate.service.UserService;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 应用 服务层实现。
 *
 * @author <a href="https://github.com/sz-xiaohuolong">不会喷火的小火龙</a>
 */
@Service
@Slf4j
public class AppServiceImpl extends ServiceImpl<AppMapper, App> implements AppService {
    @Resource private com.xhl.aicodegenerate.generation.GenerationWorkspace generationWorkspace;
    @Resource private com.xhl.aicodegenerate.observability.GenerationTraceMaintenance generationTraceMaintenance;
    @Resource private com.xhl.aicodegenerate.observability.GenerationTraceRecorder generationTraceRecorder;


    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "appName", "cover", "initPrompt", "codeGenType", "deployKey", "deployedTime",
            "priority", "userId", "editTime", "createTime", "updateTime"
    );

    @Resource
    private UserService userService;

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

    @Resource
    private ChatHistoryService chatHistoryService;

    @Resource
    private ChatMemoryProvider chatMemoryProvider;

    @Resource
    private AiCodeGenTypeRoutingService aiCodeGenTypeRoutingService;

    @Resource
    private ToolManager toolManager;

    @Resource
    private CodeGenWorkflow codeGenWorkflow;

    @Resource
    private com.xhl.aicodegenerate.service.AppScreenshotService appScreenshotService;

    @Override
    public Long addApp(AppAddRequest appAddRequest, User loginUser) {
        return addApp(appAddRequest, loginUser, java.util.UUID.randomUUID().toString());
    }

    @Override
    public Long addApp(AppAddRequest appAddRequest, User loginUser, String requestId) {
        // 参数校验
        ThrowUtils.throwIf(appAddRequest == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR);
        String initPrompt = appAddRequest.getInitPrompt();
        ThrowUtils.throwIf(StrUtil.isBlank(initPrompt), ErrorCode.PARAMS_ERROR, "初始化 prompt 不能为空");
        ThrowUtils.throwIf(initPrompt.length() > AppConstant.MAX_GENERATION_PROMPT_LENGTH,
                ErrorCode.PARAMS_ERROR, "初始化需求不能超过 20000 字符");
        GenerationModeEnum mode = GenerationModeEnum.resolve(appAddRequest.getGenerationMode());
        var trace = generationTraceRecorder == null ? null
                : generationTraceRecorder.startCreation(requestId, loginUser.getId(), mode.getValue());
        boolean saveAttempted = false;
        try {
            App app = new App();
            BeanUtil.copyProperties(appAddRequest, app);
            app.setUserId(loginUser.getId());
            app.setGenerationMode(mode.getValue());
            int appNameLength = Math.min(initPrompt.codePointCount(0, initPrompt.length()), 12);
            int appNameEnd = initPrompt.offsetByCodePoints(0, appNameLength);
            app.setAppName(initPrompt.substring(0, appNameEnd));
            CodeGenTypeEnum selectedCodeGenType = trace == null
                    ? aiCodeGenTypeRoutingService.routeCodeGenType(initPrompt)
                    : aiCodeGenTypeRoutingService.routeCodeGenType(initPrompt, trace);
            app.setCodeGenType(selectedCodeGenType.getValue());
            saveAttempted = true;
            boolean result = this.save(app);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
            if (trace != null) {
                trace.bindApplication(app.getId(), app.getCodeGenType());
                trace.finish("SUCCEEDED");
            }
            log.info("应用创建成功，ID: {}, 类型: {}", app.getId(), selectedCodeGenType.getValue());
            return app.getId();
        } catch (RuntimeException error) {
            if (trace != null) {
                if (!saveAttempted) {
                    trace.failedBeforeApplicationSave();
                }
                trace.failure(error);
                trace.finish("FAILED");
            }
            throw error;
        }
    }

    @Override
    public void validApp(App app, boolean add) {
        if (app == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        String appName = app.getAppName();
        String cover = app.getCover();
        String initPrompt = app.getInitPrompt();
        String codeGenType = app.getCodeGenType();
        String deployKey = app.getDeployKey();
        Integer priority = app.getPriority();
        if (add && StrUtil.isBlank(initPrompt)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "初始化 prompt 不能为空");
        }
        if (StrUtil.isNotBlank(appName) && appName.length() > 256) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用名称过长");
        }
        if (StrUtil.isNotBlank(cover) && cover.length() > 512) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用封面地址过长");
        }
        if (StrUtil.isNotBlank(initPrompt) && initPrompt.length() > 20000) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "初始化 prompt 过长");
        }
        if (StrUtil.isNotBlank(codeGenType) && CodeGenTypeEnum.getEnumByValue(codeGenType) == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "代码生成类型错误");
        }
        if (StrUtil.isNotBlank(deployKey) && deployKey.length() > 64) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "部署标识过长");
        }
        if (priority != null && priority < 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "优先级不能小于 0");
        }
    }

    @Override
    public QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest) {
        if (appQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数为空");
        }
        Long id = appQueryRequest.getId();
        String appName = appQueryRequest.getAppName();
        String cover = appQueryRequest.getCover();
        String initPrompt = appQueryRequest.getInitPrompt();
        String codeGenType = appQueryRequest.getCodeGenType();
        String deployKey = appQueryRequest.getDeployKey();
        Integer priority = appQueryRequest.getPriority();
        Long userId = appQueryRequest.getUserId();
        String sortField = appQueryRequest.getSortField();
        String sortOrder = appQueryRequest.getSortOrder();
        QueryWrapper queryWrapper = QueryWrapper.create()
                .eq("id", id)
                .eq("codeGenType", codeGenType)
                .eq("deployKey", deployKey)
                .eq("priority", priority)
                .eq("userId", userId)
                .like("appName", appName)
                .like("cover", cover)
                .like("initPrompt", initPrompt);
        if (StrUtil.isNotBlank(sortField) && ALLOWED_SORT_FIELDS.contains(sortField)) {
            queryWrapper.orderBy(sortField, "ascend".equals(sortOrder));
        }
        return queryWrapper;
    }

    @Override
    public AppVO getAppVO(App app) {
        AppVO appVO = buildAppVO(app);
        if (appVO != null && ObjUtil.isNotEmpty(app.getUserId())) {
            User user = userService.getById(app.getUserId());
            appVO.setUser(userService.getUserVO(user));
        }
        return appVO;
    }

    private AppVO buildAppVO(App app) {
        if (app == null) {
            return null;
        }
        AppVO appVO = new AppVO();
        BeanUtil.copyProperties(app, appVO);
        appVO.setGenerationMode(GenerationModeEnum.resolve(app.getGenerationMode()).getValue());
        if (StrUtil.isBlank(app.getCodeGenType()) && StrUtil.isNotBlank(app.getInitPrompt())) {
            try {
                CodeGenTypeEnum deduced = aiCodeGenTypeRoutingService.routeCodeGenType(app.getInitPrompt());
                if (deduced != null) {
                    app.setCodeGenType(deduced.getValue());
                    this.updateById(app);
                    appVO.setCodeGenType(deduced.getValue());
                    log.info("应用 ID: {} codeGenType 为空，已自动推断并修复为: {}", app.getId(), deduced.getValue());
                }
            } catch (Exception e) {
                log.warn("自动补全应用 codeGenType 异常: {}", e.getMessage());
            }
        }
        return appVO;
    }

    /**
     * 把数据库查出来的 List<App> 转成前端需要的 List<AppVO>，并且给每个 AppVO 填上创建用户信息 UserVO。
     * @param appList 应用列表
     * @return
     */
    @Override
    public List<AppVO> getAppVOList(List<App> appList) {
        if (CollUtil.isEmpty(appList)) {
            return new ArrayList<>();
        }
        // 批量获取用户信息，避免 N+1 查询问题，从应用列表里提取所有 userId
        Set<Long> userIds = appList.stream()
                .map(App::getUserId)
                .collect(Collectors.toSet());
        //一次性查出所有用户，并转成 Map
        Map<Long, UserVO> userVOMap = userService.listByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, userService::getUserVO));
        //把每个 App 转成 AppVO，并设置用户信息
        return appList.stream().map(app -> {
            AppVO appVO = buildAppVO(app);
            UserVO userVO = userVOMap.get(app.getUserId());
            appVO.setUser(userVO);
            return appVO;
        }).collect(Collectors.toList());
    }

    @Override
    public Flux<String> chatToGenCode(Long appId, String message, User loginUser) {
        // 1. 参数校验
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 不能为空");
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAMS_ERROR, "用户消息不能为空");
        // 2. 查询应用信息
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        // 3. 验证用户是否有权限访问该应用，仅本人可以生成代码
        if (!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限访问该应用");
        }
        GenerationModeEnum generationMode = GenerationModeEnum.resolve(app.getGenerationMode());
        // 4. 获取应用的代码生成类型
        String codeGenTypeStr = app.getCodeGenType();
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(codeGenTypeStr);
        if (codeGenTypeEnum == null) {
            // 自愈兜底：若应用由于历史异常或未设置类型导致 codeGenType 为空，通过 initPrompt / 当前用户输入动态推断并持久化修复
            String routingPrompt = StrUtil.isNotBlank(app.getInitPrompt()) ? app.getInitPrompt() : message;
            codeGenTypeEnum = aiCodeGenTypeRoutingService.routeCodeGenType(routingPrompt);
            if (codeGenTypeEnum != null) {
                app.setCodeGenType(codeGenTypeEnum.getValue());
                this.updateById(app);
                log.info("应用 ID: {} codeGenType 为空，已自动推断并修复为: {}", appId, codeGenTypeEnum.getValue());
            } else {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "不支持的代码生成类型");
            }
        }
        // 5. 先初始化 app 级别对话记忆。
        // 注意：必须在调用 AI 前初始化，避免本次 @UserMessage 被数据库恢复逻辑重复加载。
        AppChatMemoryId memoryId = new AppChatMemoryId(appId, loginUser.getId());
        chatMemoryProvider.get(memoryId).messages();
        if (generationMode == GenerationModeEnum.WORKFLOW) {
            return codeGenWorkflow.generateForApp(message, appId, loginUser.getId(), codeGenTypeEnum,
                    chatMemoryProvider.get(memoryId));
        }
        // 6. 调用 AI 生成代码。用户消息和 AI 回复不在这里手动保存，
        // 而是由 LangChain4j 更新 ChatMemory 时统一进入 DatabaseLoadingChatMemoryStore。
        try {
            Flux<String> originFlux = aiCodeGeneratorFacade.generateAndSaveCodeStream(message, codeGenTypeEnum, memoryId);
            // 处理成json格式并返回给前端
            return StreamHandlerExecutor.execute(originFlux, codeGenTypeEnum, appId, loginUser.getId(), chatHistoryService, toolManager)
                    .doOnError(e -> saveErrorMessage(memoryId, e));
        } catch (Exception e) {
            saveErrorMessage(memoryId, e);
            throw e;
        }
    }

    private void saveErrorMessage(AppChatMemoryId memoryId, Throwable e) {
        try {
            // 失败消息也通过 ChatMemory 写入，让它走同一条“先 DB 后 Redis”的保存链路。
            chatMemoryProvider.get(memoryId).add(AiMessage.from("AI 回复失败：" + e.getMessage()));
        } catch (Exception ignored) {
            // 保留原始异常，不用错误记录失败覆盖 AI 调用失败的原因。
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteApp(Long appId) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 不能为空");
        boolean result = this.removeById(appId);
        if (result) {
            chatHistoryService.deleteByAppId(appId);
            generationTraceMaintenance.applicationDeleted(appId);
        }
        return result;
    }

    @Override
    public String deployApp(Long appId, User loginUser) {
        // 1. 参数校验
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 不能为空");
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        // 2. 查询应用信息
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        // 3. 验证用户是否有权限访问该应用，仅本人可以部署应用
        if (!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限访问该应用");
        }
        // 4. 检查是否有deployKey，如果没有，则生成一个
        String deployKey = app.getDeployKey();
        if (StrUtil.isBlank(deployKey)) {
            deployKey = RandomUtil.randomString(6);
        }

        // 5. 获取代码生成类型
        String codeGenType = app.getCodeGenType();
        String sourceDirName = codeGenType + "_" + appId;
        String sourceDirPath = generationWorkspace.published(appId, codeGenType).toString();

        // 6. 检查路径是否存在
        File sourceDir = new File(sourceDirPath);
        if (!sourceDir.exists() || !sourceDir.isDirectory()) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "应用代码不存在，请先生成代码");
        }

        // 7. Vue 项目特殊处理：执行构建
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(codeGenType);
        if (codeGenTypeEnum == CodeGenTypeEnum.VUE_PROJECT) {
            // Vue 项目需要构建
            // 部署消费最近一次通过交付检查的产物，不在成功源码目录重新构建。
            // 检查 dist 目录是否存在
            File distDir = new File(sourceDirPath, "dist");
            ThrowUtils.throwIf(!distDir.exists(), ErrorCode.SYSTEM_ERROR, "Vue 项目构建完成但未生成 dist 目录");
            // 将 dist 目录作为部署源
            sourceDir = distDir;
            log.info("Vue 项目构建成功，将部署 dist 目录: {}", distDir.getAbsolutePath());
        }

        // 8. 复制文件到部署目录
        String deployDirPath = AppConstant.CODE_DEPLOY_ROOT_DIR + File.separator + deployKey;
        try {
            FileUtil.copyContent(sourceDir, new File(deployDirPath), true);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "部署失败：" + e.getMessage());
        }
        // 8. 更新数据库
        App updateApp = new App();
        updateApp.setId(appId);
        updateApp.setDeployKey(deployKey);
        updateApp.setDeployedTime(LocalDateTime.now());
        boolean updateResult = this.updateById(updateApp);
        ThrowUtils.throwIf(!updateResult, ErrorCode.OPERATION_ERROR, "更新应用部署信息失败");

        // 异步触发部署版真实封面截图
        try {
            appScreenshotService.captureAppCoverAsync(appId, deployDirPath);
        } catch (Exception e) {
            log.warn("部署成功后触发封面截图异常: appId={}, error={}", appId, e.getMessage());
        }

        // 9. 返回可访问的URL
        return String.format("%s/%s/",AppConstant.CODE_DEPLOY_HOST, deployKey);
    }
}
