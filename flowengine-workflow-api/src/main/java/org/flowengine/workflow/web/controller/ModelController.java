package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ModelCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ModelUpdateDTO;
import org.flowengine.workflow.application.workflow.service.ModelApplicationService;
import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.result.R;
import org.flowengine.workflow.web.controller.util.ModelIdResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "流程模型管理")
@RequestMapping({"/workflow/model", "/workflow/workflow/bpmn-editor", "/workflow/workflow/work-name-expression"})
public class ModelController {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(ModelController.class);

    private final ModelApplicationService modelApplicationService;
    private final ModelIdResolver modelIdResolver;

    /**
     * 全局请求日志拦截器：所有 /workflow/model/* 请求都会打印日志
     * 增强版：打印调用栈、请求头、IP、用户、QueryString、Body 等全部上下文
     */
    @org.springframework.web.bind.annotation.ModelAttribute
    public void logRequest(
            jakarta.servlet.http.HttpServletRequest request,
            @org.springframework.web.bind.annotation.RequestBody(required = false) Object body) throws java.io.IOException {

        // ===== 1) 调用方信息 =====
        String remoteAddr = request.getRemoteAddr();
        String remoteHost = request.getRemoteHost();
        int remotePort = request.getRemotePort();
        String localAddr = request.getLocalAddr();
        String scheme = request.getScheme();
        boolean secure = request.isSecure();
        String contentType = request.getContentType();
        String characterEncoding = request.getCharacterEncoding();

        // ===== 2) 请求头（关键信息） =====
        String userAgent = request.getHeader("User-Agent");
        String referer = request.getHeader("Referer");
        String origin = request.getHeader("Origin");
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.length() > 30) {
            authorization = authorization.substring(0, 30) + "...(len=" + authorization.length() + ")";
        }
        String saToken = request.getHeader("satoken");
        String cookie = request.getHeader("Cookie");
        if (cookie != null && cookie.length() > 80) {
            cookie = cookie.substring(0, 80) + "...(len=" + cookie.length() + ")";
        }

        // ===== 3) QueryString + PathVariables =====
        String queryString = request.getQueryString();
        Map<String, String[]> parameterMap = request.getParameterMap();
        StringBuilder params = new StringBuilder();
        if (parameterMap != null && !parameterMap.isEmpty()) {
            parameterMap.forEach((k, v) -> params.append(k).append("=")
                    .append(v == null ? "null" : String.join(",", v)).append("&"));
        }

        // ===== 4) Body（如果是流只能读一次，缓存到 attribute） =====
        String bodyStr;
        if (body != null) {
            bodyStr = body.toString();
            if (bodyStr.length() > 2000) {
                bodyStr = bodyStr.substring(0, 2000) + "...(截断, 总长=" + bodyStr.length() + ")";
            }
        } else {
            bodyStr = "null";
        }

        // ===== 5) 当前登录用户（避免抛异常） =====
        String loginId = "未登录";
        try {
            loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            loginId = "未登录(" + e.getClass().getSimpleName() + ")";
        }

        // ===== 6) Session + Attributes 摘要 =====
        String sessionId = request.getRequestedSessionId();
        Object traceId = request.getAttribute("traceId");
        if (traceId == null) {
            traceId = java.util.UUID.randomUUID().toString().substring(0, 8);
            request.setAttribute("traceId", traceId);
        }

        // ===== 7) 调用栈：前 5 层（用于定位是谁在死循环调用） =====
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        StringBuilder stackTrace = new StringBuilder();
        int maxDepth = Math.min(10, stack.length);
        for (int i = 0; i < maxDepth; i++) {
            StackTraceElement elem = stack[i];
            // 跳过 JDK 自身栈
            if (elem.getClassName().startsWith("java.")
                    || elem.getClassName().startsWith("javax.")
                    || elem.getClassName().startsWith("jakarta.")
                    || elem.getClassName().startsWith("sun.")
                    || elem.getClassName().startsWith("org.springframework.web.")
                    || elem.getClassName().startsWith("org.apache.catalina.")) {
                continue;
            }
            stackTrace.append("\n    at ").append(elem.getClassName())
                    .append(".").append(elem.getMethodName())
                    .append("(").append(elem.getFileName())
                    .append(":").append(elem.getLineNumber()).append(")");
            if (stackTrace.length() > 800) break;
        }

        // ===== 8) 输出：单行汇总 + 多行详情 =====

    }

    private Long resolve(String id) {
        return modelIdResolver.resolve(id);
    }

    private Long resolveOrThrow(String id) {
        Long resolved = resolve(id);
        if (resolved == null) {
            throw new IllegalArgumentException("无法解析 modelId: " + id);
        }
        return resolved;
    }

    @PostMapping("/create")
    @Operation(summary = "创建流程模型", description = "创建一个新的流程模型")
    @SaCheckPermission("flow:model:add")
    public R<WorkflowModelVO> createModel(@Valid @RequestBody ModelCreateDTO dto) {

        String userId = StpUtil.getLoginIdAsString();

        try {
            WorkflowModelVO model = modelApplicationService.createModel(dto, userId);

            return R.ok(model);
        } catch (Exception e) {
            // 20260907-chenweihua-代码规范：替换printStackTrace为logger，修复CODE-H2
            log.error("创建模型异常", e);
            throw e;
        }
    }

    @PutMapping("/update/{id}")
    @Operation(summary = "更新流程模型", description = "更新指定的流程模型")
    @SaCheckPermission("flow:model:edit")
    public R<WorkflowModelVO> updateModel(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id,
            @Valid @RequestBody ModelUpdateDTO dto) {

        String userId = StpUtil.getLoginIdAsString();

        Long resolvedId = resolve(id);
        if (resolvedId == null) {

            return R.fail("无法解析模型ID: " + id);
        }

        try {
            WorkflowModelVO model = modelApplicationService.updateModel(resolvedId, dto, userId);

            return R.ok(model);
        } catch (Exception e) {
            // 20260907-chenweihua-代码规范：替换printStackTrace为logger，修复CODE-H2
            log.error("更新模型异常", e);
            throw e;
        }
    }

    @PostMapping("/publish/{id}")
    @Operation(summary = "发布流程模型", description = "发布指定的流程模型到Flowable引擎")
    @SaCheckPermission("flow:model:deploy")
    public R<String> publishModel(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        logger.info("发布流程模型: id={}", resolvedId);
        String result = modelApplicationService.publishModel(resolvedId);
        if (result != null && result.startsWith("SKIP:")) {
            return R.ok(result, "XML 内容无变化，已跳过部署");
        }
        return R.ok(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "获取模型详情", description = "获取指定模型的详细信息")
    public R<WorkflowModelVO> getModel(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        WorkflowModelVO model = modelApplicationService.getModel(resolvedId);
        return R.ok(model);
    }

    @GetMapping("/by-key/{modelKey}")
    @Operation(summary = "根据Key获取模型", description = "根据模型Key获取模型信息")
    public R<WorkflowModelVO> getModelByKey(
            @Parameter(description = "模型Key") @PathVariable String modelKey) {
        WorkflowModelVO model = modelApplicationService.getModelByKey(modelKey);
        return R.ok(model);
    }

    @GetMapping("/list")
    @Operation(summary = "获取模型列表", description = "获取流程模型列表(兼容旧前端分页)")
    public R<Map<String, Object>> getModels(
            @Parameter(description = "分类ID") @RequestParam(required = false) String categoryId,
            @Parameter(description = "关键字搜索") @RequestParam(required = false) String name,
            @RequestParam Map<String, String> allParams) {
        long t0 = System.currentTimeMillis();
        // 兼容旧前端：同时支持 pageNum/pageSize 和 page/size 参数
        String pageStr = allParams.getOrDefault("pageNum", allParams.getOrDefault("page", "1"));
        String sizeStr = allParams.getOrDefault("pageSize", allParams.getOrDefault("size", "10"));

        int effectivePageNum = 1;
        int effectivePageSize = 10;
        try {
            effectivePageNum = Integer.parseInt(pageStr);
            effectivePageSize = Integer.parseInt(sizeStr);
        } catch (NumberFormatException e) {
            // 使用默认值
        }

        if (effectivePageNum < 1) effectivePageNum = 1;
        if (effectivePageSize < 1) effectivePageSize = 10;

        logger.info("获取模型列表: categoryId={}, name={}, page={}, size={}", categoryId, name, effectivePageNum, effectivePageSize);
        try {
            var pageResult = modelApplicationService.getModelsPage(name, categoryId, effectivePageNum, effectivePageSize);

            // 兼容前端期望的字段名：pageNum/pageSize
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("list", pageResult.getList());
            payload.put("total", pageResult.getTotal());
            payload.put("pageNum", pageResult.getPageNo());
            payload.put("pageSize", pageResult.getPageSize());

            return R.ok(payload);
        } catch (Exception e) {
            // 20260907-chenweihua-代码规范：替换printStackTrace为logger，修复CODE-H2
            log.error("查询模型列表异常", e);
            throw e;
        }
    }

    @DeleteMapping("/delete/{id}")
    @Operation(summary = "删除流程模型", description = "删除指定的流程模型(软删除)")
    @SaCheckPermission("flow:model:remove")
    public R<Void> deleteModel(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        logger.info("删除流程模型(软删除): id={}", resolvedId);
        modelApplicationService.deleteModel(resolvedId);
        return R.ok();
    }

    @PostMapping("/authenticDelModelInfo")
    @Operation(summary = "真实删除流程模型", description = "真实删除指定的流程模型(不可恢复)")
    @SaCheckPermission("flow:model:remove")
    public R<Void> authenticDeleteModel(
            @Parameter(description = "模型ID") @RequestParam(required = true) String modelId) {
        logger.info("真实删除流程模型: modelId={}", modelId);
        modelApplicationService.authenticDeleteModel(modelId);
        return R.ok();
    }

    @PostMapping("/{id}/external-use")
    @Operation(summary = "更新模型外部使用", description = "更新流程模型外部使用开关")
    @SaCheckPermission("flow:model:edit")
    public R<Void> updateExternalUse(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id,
            @Parameter(description = "外部使用标识 0/1") @RequestParam Integer externalUse) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        modelApplicationService.updateModelExternalUse(resolvedId, String.valueOf(externalUse));
        return R.ok();
    }

    @GetMapping("/export/{id}")
    @Operation(summary = "导出流程模型", description = "导出流程模型为JSON格式")
    public ResponseEntity<byte[]> exportModel(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) throws IOException {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return ResponseEntity.badRequest().build();
        }
        logger.info("导出流程模型: id={}", resolvedId);

        byte[] data = modelApplicationService.exportModelToFile(resolvedId);
        String fileName = "model_" + resolvedId + ".json";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setContentDispositionFormData("attachment", fileName);

        return ResponseEntity.ok().headers(headers).body(data);
    }

    @GetMapping("/export/{id}/json")
    @Operation(summary = "导出流程模型(JSON)", description = "导出流程模型为JSON对象")
    public R<Map<String, Object>> exportModelJson(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        logger.info("导出流程模型JSON: id={}", resolvedId);
        return R.ok(modelApplicationService.exportModel(resolvedId));
    }

    @PostMapping("/import")
    @Operation(summary = "导入流程模型", description = "从JSON文件导入流程模型")
    @SaCheckPermission("flow:model:add")
    public R<WorkflowModelVO> importModel(
            @Parameter(description = "模型文件") @RequestParam("file") MultipartFile file) throws IOException {
        String userId = StpUtil.getLoginIdAsString();
        logger.info("导入流程模型: fileName={}, userId={}", file.getOriginalFilename(), userId);
        WorkflowModelVO model = modelApplicationService.importModel(file, userId);
        return R.ok(model);
    }

    @PostMapping("/copy/{id}")
    @Operation(summary = "复制流程模型", description = "复制指定的流程模型")
    @SaCheckPermission("flow:model:add")
    public R<WorkflowModelVO> copyModel(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        String userId = StpUtil.getLoginIdAsString();
        logger.info("复制流程模型: id={}, userId={}", resolvedId, userId);
        WorkflowModelVO model = modelApplicationService.copyModel(resolvedId, userId);
        return R.ok(model);
    }

    @PostMapping("/updataProcInst")
    @Operation(summary = "更新流程实例配置", description = "更新流程实例的按钮、显示等配置")
    @SaCheckPermission("flow:model:edit")
    public R<Void> updateProcInst(@RequestBody Map<String, Object> config) {
        logger.info("更新流程实例配置: {}", config);
        modelApplicationService.updateProcInstConfig(config);
        return R.ok();
    }

    @PostMapping("/saveWorkNameExpression")
    @Operation(summary = "保存工作名称表达式", description = "保存流程的工作名称表达式配置")
    public R<Void> saveWorkNameExpression(@RequestBody Map<String, Object> params) {
        logger.info("保存工作名称表达式: {}", params);
        modelApplicationService.saveWorkNameExpression(params);
        return R.ok();
    }

    @PostMapping("/preview")
    @Operation(summary = "预览工作名称表达式(兼容)")
    public R<Map<String, Object>> previewWorkNameExpression(@RequestBody Map<String, Object> params) {
        String expression = stringValue(params.get("workNameExpression"), stringValue(params.get("expression"), ""));
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("expression", expression);
        payload.put("preview", expression);
        payload.put("valid", expression != null && !expression.isBlank());
        return R.ok(payload);
    }

    @PostMapping("/validate-expression")
    @Operation(summary = "校验工作名称表达式(兼容)")
    public R<Map<String, Object>> validateWorkNameExpression(@RequestBody Map<String, Object> params) {
        String expression = stringValue(params.get("workNameExpression"), stringValue(params.get("expression"), ""));
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("valid", expression != null && !expression.isBlank());
        payload.put("message", expression != null && !expression.isBlank() ? "校验通过" : "表达式不能为空");
        return R.ok(payload);
    }

    @GetMapping("/getCountFlowByType")
    @Operation(summary = "按分类统计流程数量", description = "根据分类ID统计流程实例数量")
    public R<Map<String, Integer>> getCountFlowByType(
            @Parameter(description = "分类ID") @RequestParam(required = false, defaultValue = "") String groupId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        logger.info("按分类统计流程数量: groupId={}, me={}", groupId, me);
        me = CurrentUser.id(me);
        Map<String, Integer> counts = modelApplicationService.getCountFlowByType(groupId, me);
        return R.ok(counts);
    }

    @GetMapping("/getCountFlow")
    @Operation(summary = "统计流程实例数量", description = "统计指定流程的实例数量和耗时")
    public R<Map<String, Integer>> getCountFlow(
            @Parameter(description = "流程ID") @RequestParam String flowId,
            @Parameter(description = "月份") @RequestParam String moth) {
        logger.info("统计流程实例数量: flowId={}, moth={}", flowId, moth);
        Map<String, Integer> counts = modelApplicationService.getCountFlow(flowId, moth);
        return R.ok(counts);
    }

    @GetMapping("/getFlowSet")
    @Operation(summary = "获取流程看板设置", description = "获取流程的看板配置和统计数据")
    public R<Map<String, Object>> getFlowSet(
            @Parameter(description = "模型ID") @RequestParam String modelid,
            @Parameter(description = "用户ID") @RequestParam String me) {
        logger.info("获取流程看板设置: modelid={}, me={}", modelid, me);
        me = CurrentUser.id(me);
        Map<String, Object> flowSet = modelApplicationService.getFlowSet(modelid, me);
        return R.ok(flowSet);
    }

    @GetMapping("/getkbSet")
    @Operation(summary = "获取看板统计数据", description = "获取流程看板的统计数据")
    public R<Object> getKbSet(@Parameter(description = "模型ID") @RequestParam String modelid) {
        logger.info("获取看板统计数据: modelid={}", modelid);
        Object kbSet = modelApplicationService.getKbSet(modelid);
        return R.ok(kbSet);
    }

    @PostMapping("/saveDataSourceParamTest")
    @Operation(summary = "保存数据源参数测试", description = "测试保存步骤表单数据源配置")
    public R<Void> saveDataSourceParamTest(@RequestBody Map<String, Object> params) {
        logger.info("保存数据源参数测试: {}", params);
        modelApplicationService.saveDataSourceParamTest(params);
        return R.ok();
    }

    @PostMapping("/stepFormSpecifyDataSourceCheck")
    @Operation(summary = "校验步骤表单数据源", description = "校验步骤表单指定数据源配置")
    public R<String> stepFormSpecifyDataSourceCheck(@RequestBody Map<String, Object> params) {
        logger.info("校验步骤表单数据源: {}", params);
        String result = modelApplicationService.stepFormSpecifyDataSourceCheck(params);
        return R.ok("success", result);
    }

    @PostMapping({"/validate", "/validateBpmn", "/check"})
    @Operation(summary = "校验BPMN模型", description = "校验BPMN设计器模型内容")
    public R<Map<String, Object>> validateModel(@RequestBody Map<String, Object> params) {
        logger.info("校验BPMN模型: {}", params);
        return R.ok(modelApplicationService.validateBpmnModel(params));
    }

    /**
     * 获取模型步骤列表（兼容旧端 /workflow/model/steps/{modelId}）
     */
    @GetMapping("/steps/{modelId}")
    @Operation(summary = "获取模型步骤列表(兼容)", description = "获取流程的所有步骤，用于步骤设置页面")
    public R<Map<String, Object>> getModelSteps(
            @Parameter(description = "模型ID") @PathVariable String modelId) {
        logger.info("获取模型步骤: modelId={}", modelId);
        Map<String, Object> result = modelApplicationService.getModelSteps(modelId);
        return R.ok(result);
    }

    @PostMapping({"/save", "/saveModel", "/saveBpmn"})
    @Operation(summary = "保存BPMN模型(兼容)", description = "兼容BPMN设计器保存入口")
    @SaCheckPermission("flow:model:edit")
    public R<WorkflowModelVO> saveBpmnModel(@RequestBody Map<String, Object> params) {
        Map<String, Object> validation = modelApplicationService.validateBpmnModel(params);
        if (!Boolean.TRUE.equals(validation.get("valid"))) {
            return R.fail(String.valueOf(validation.get("message")));
        }
        Long id = parseLong(params.get("id"));
        if (id == null) {
            ModelCreateDTO dto = new ModelCreateDTO();
            dto.setModelKey(stringValue(params.get("modelKey"), stringValue(params.get("key"), null)));
            dto.setModelName(stringValue(params.get("modelName"), stringValue(params.get("name"), null)));
            dto.setCategoryId(parseLong(firstPresent(params, "categoryId", "category")));
            dto.setDescription(stringValue(params.get("description"), null));
            dto.setModelEditorJson(stringValue(params.get("modelEditorJson"), stringValue(params.get("bpmnXml"), null)));
            dto.setFormJson(stringValue(params.get("formJson"), null));
            dto.setFormType(stringValue(params.get("formType"), null));
            return R.ok(modelApplicationService.createModel(dto, StpUtil.getLoginIdAsString()));
        }
        ModelUpdateDTO dto = new ModelUpdateDTO();
        dto.setModelName(stringValue(params.get("modelName"), stringValue(params.get("name"), null)));
        dto.setCategoryId(parseLong(firstPresent(params, "categoryId", "category")));
        dto.setDescription(stringValue(params.get("description"), null));
        dto.setModelEditorJson(stringValue(params.get("modelEditorJson"), stringValue(params.get("bpmnXml"), null)));
        dto.setFormJson(stringValue(params.get("formJson"), null));
        dto.setFormType(stringValue(params.get("formType"), null));
        return R.ok(modelApplicationService.updateModel(id, dto, StpUtil.getLoginIdAsString()));
    }

    @PostMapping({"/deploy", "/publish", "/release"})
    @Operation(summary = "发布BPMN模型(兼容)", description = "兼容BPMN设计器发布入口")
    @SaCheckPermission("flow:model:deploy")
    public R<String> deployBpmnModel(@RequestBody Map<String, Object> params) {
        Long id = parseLong(params.get("id"));
        if (id == null) {
            id = parseLong(params.get("modelId"));
        }
        if (id == null) {
            return R.fail("模型ID不能为空");
        }
        try {
            String result = modelApplicationService.publishModel(id);
            if (result != null && result.startsWith("SKIP:")) {
                return R.ok(result, "XML 内容无变化，已跳过部署");
            }
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            logger.error("发布BPMN模型失败: id={}", id, e);
            return R.fail(e.getMessage());
        }
    }

    private Long parseLong(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String stringValue(Object value, String defaultValue) {
        return value == null ? defaultValue : value.toString();
    }

    /**
     * 取第一个非 null 的 key 对应值。
     * <p>分类ID 有 categoryId / category 两个历史别名，这里统一在入口收敛，
     * 免得每个 setter 调用点各写一遍 stringValue 嵌套。
     */
    private Object firstPresent(Map<String, Object> params, String primaryKey, String aliasKey) {
        Object value = params.get(primaryKey);
        return value != null ? value : params.get(aliasKey);
    }

    // ==================== 兼容旧接口 /model/* ====================

    /**
     * 获取模型详情（兼容旧端 /model/findOne）
     */
    @GetMapping("/findOne")
    @Operation(summary = "获取模型详情(兼容)")
    public R<WorkflowModelVO> findOne(@RequestParam(required = true) String id) {
        Long resolvedId = resolve(id);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        WorkflowModelVO model = modelApplicationService.getModel(resolvedId);
        return R.ok(model);
    }

    /**
     * 获取单个模型（兼容旧端 /model/getOneModel）
     */
    @PostMapping("/getOneModel")
    @Operation(summary = "获取单个模型(兼容)")
    public R<WorkflowModelVO> getOneModel(@RequestParam(required = true) String id) {
        return findOne(id);
    }

    /**
     * 获取模型列表（兼容旧端 /model/allList）
     */
    @GetMapping("/allList")
    @Operation(summary = "获取全部模型列表(兼容旧端)")
    public R<Map<String, Object>> getAllModels(
            @RequestParam(required = false, defaultValue = "") String name,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "100") Integer size) {
        // 旧端分页参数可能是 page/size 或 pageNum/pageSize
        int pageNum = page != null && page > 0 ? page : 1;
        int pageSize = size != null && size > 0 ? size : 100;
        var pageResult = modelApplicationService.getModelsPage(name, null, pageNum, pageSize);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("list", pageResult.getList());
        payload.put("total", pageResult.getTotal());
        payload.put("pageNum", pageResult.getPageNo());
        payload.put("pageSize", pageResult.getPageSize());
        return R.ok(payload);
    }

    /**
     * 分页获取模型列表（兼容旧端 /model/list）
     */
    @GetMapping("/pageList")
    @Operation(summary = "分页获取模型列表(兼容旧端)")
    public R<Map<String, Object>> getPageModels(
            @RequestParam(required = false, defaultValue = "") String name,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size) {
        int pageNum = page != null && page > 0 ? page : 1;
        int pageSize = size != null && size > 0 ? size : 10;
        var pageResult = modelApplicationService.getModelsPage(name, null, pageNum, pageSize);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("list", pageResult.getList());
        payload.put("total", pageResult.getTotal());
        payload.put("pageNum", pageResult.getPageNo());
        payload.put("pageSize", pageResult.getPageSize());
        return R.ok(payload);
    }

    /**
     * 恢复模型（兼容旧端 /model/restoreModel）
     */
    @GetMapping("/restoreModel")
    @Operation(summary = "恢复已删除的模型(兼容旧端)")
    public R<?> restoreModel(@RequestParam(required = true) String modelId) {
        Long resolvedId = resolve(modelId);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + modelId);
        }
        try {
            modelApplicationService.restoreModel(resolvedId);
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("data", true);
            result.put("code", "0");
            return R.ok(result);
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 更新模型状态（兼容旧端 /model/updateStatus）
     * 用于切换模型的发布状态（draft/published）
     *
     * <p>20261015-A0-2 第 7 批：原先此处直连 {@code WorkflowModelMapper} 做 selectById +
     * updateById 整行覆盖，状态取值校验也写在这里；现按分层要求下沉到应用层
     * {@code ModelApplicationService#updateModelStatus}，Controller 只做参数接收与转发。
     */
    @PostMapping("/updateStatus")
    @Operation(summary = "更新模型状态(兼容旧端)")
    public R<?> updateStatus(@RequestParam(required = true) String modelId,
                            @RequestParam(required = true) String status) {
        Long resolvedId = resolve(modelId);
        if (resolvedId == null) {
            return R.fail("无法解析模型ID: " + modelId);
        }
        try {
            int affected = modelApplicationService.updateModelStatus(resolvedId, status);
            // 影响行数为 0 说明目标行不存在或已被逻辑删除，按原口径回“模型不存在”
            if (affected == 0) {
                return R.fail("模型不存在: " + modelId);
            }
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("code", "0");
            result.put("success", true);
            return R.ok(result);
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }
}
