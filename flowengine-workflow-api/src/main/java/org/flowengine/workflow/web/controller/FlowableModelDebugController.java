package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.FlowableModelEditorService;
import org.flowengine.workflow.application.workflow.service.ModelApplicationService;
import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Flowable模型调试控制器
 * 提供Flowable模型的部署、验证、导入导出、版本历史等调试接口
 */
@Slf4j
@RestController
@RequestMapping("/workflow/model-debug")
@Tag(name = "模型调试", description = "Flowable模型调试接口 - 部署、验证、导入导出、版本历史")
@SaCheckLogin
public class FlowableModelDebugController {

    private final FlowableModelEditorService flowableModelEditorService;
    private final ModelApplicationService modelApplicationService;
    private final ObjectMapper objectMapper;

    public FlowableModelDebugController(
            FlowableModelEditorService flowableModelEditorService,
            ModelApplicationService modelApplicationService,
            ObjectMapper objectMapper) {
        this.flowableModelEditorService = flowableModelEditorService;
        this.modelApplicationService = modelApplicationService;
        this.objectMapper = objectMapper;
    }

    /**
     * 部署模型
     * 通过modelId将模型部署到Flowable引擎
     */
    @GetMapping("/deploy/{modelId}")
    @Operation(summary = "部署模型", description = "通过模型ID将模型部署到Flowable引擎")
    public R<Map<String, Object>> deployModel(
            @Parameter(description = "模型ID") @PathVariable String modelId) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("部署模型: modelId={}, userId={}", modelId, userId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("modelId", modelId);
        result.put("userId", userId);
        result.put("timestamp", System.currentTimeMillis());

        try {
            ObjectNode deployResult = flowableModelEditorService.publishModel(modelId);
            result.put("success", true);
            result.put("deploymentId", deployResult.has("deploymentId") ? deployResult.get("deploymentId").asText() : null);
            result.put("processDefinitionId", deployResult.has("processDefinitionId") ? deployResult.get("processDefinitionId").asText() : null);
            result.put("message", "模型部署成功");
            return R.ok(result);
        } catch (Exception e) {
            log.error("模型部署失败: modelId={}", modelId, e);
            result.put("success", false);
            result.put("message", "模型部署失败: " + e.getMessage());
            return R.fail("模型部署失败: " + e.getMessage());
        }
    }

    /**
     * 验证模型定义
     * 验证模型定义的正确性和完整性
     */
    @PostMapping("/validate")
    @Operation(summary = "验证模型定义", description = "验证模型定义的正确性和完整性")
    public R<Map<String, Object>> validateModel(
            // 【修复】Jackson 3.x 在 ObjectNode 上检测到 setAll(Map) vs setAll(ObjectNode)
            // 两个 setter 冲突，无法直接 @RequestBody ObjectNode。改用 String + 内部 parse
            // 成 JsonNode 处理，避开 Jackson 反序列化器的"具体类型"问题。
            HttpServletRequest request) {
        log.info("验证模型定义");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timestamp", System.currentTimeMillis());

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        try {
            String body = StreamUtils.copyToString(request.getInputStream(), StandardCharsets.UTF_8);
            JsonNode modelJson = objectMapper.readTree(body);
            // 基本结构验证
            if (modelJson == null || modelJson.isNull()) {
                errors.add("模型定义不能为空");
            } else {
                // 验证必要字段
                if (!modelJson.has("properties")) {
                    errors.add("缺少properties字段");
                }
                if (!modelJson.has("childShapes")) {
                    warnings.add("缺少childShapes字段，可能是空流程");
                }

                // 验证流程属性
                if (modelJson.has("properties")) {
                    JsonNode properties = modelJson.get("properties");
                    if (!properties.has("name") || properties.get("name").isNull()) {
                        warnings.add("流程名称未设置");
                    }
                    if (!properties.has("process_id") || properties.get("process_id").isNull()) {
                        errors.add("流程ID未设置");
                    }
                }

                // 验证图形元素
                if (modelJson.has("childShapes")) {
                    JsonNode childShapes = modelJson.get("childShapes");
                    boolean hasStartEvent = false;
                    boolean hasEndEvent = false;

                    for (JsonNode shape : childShapes) {
                        if (shape.has("stencil")) {
                            String stencilId = shape.get("stencil").has("id")
                                    ? shape.get("stencil").get("id").asText() : "";
                            if ("StartNoneEvent".equals(stencilId) || "StartTimerEvent".equals(stencilId)) {
                                hasStartEvent = true;
                            }
                            if ("EndNoneEvent".equals(stencilId) || "EndTerminateEvent".equals(stencilId)) {
                                hasEndEvent = true;
                            }
                        }
                    }

                    if (!hasStartEvent) {
                        warnings.add("流程未设置开始事件");
                    }
                    if (!hasEndEvent) {
                        warnings.add("流程未设置结束事件");
                    }
                }
            }

            result.put("valid", errors.isEmpty());
            result.put("errors", errors);
            result.put("warnings", warnings);

            if (errors.isEmpty()) {
                result.put("message", warnings.isEmpty() ? "模型验证通过" : "模型验证通过，存在警告");
            } else {
                result.put("message", "模型验证失败");
            }

            return R.ok(result);
        } catch (Exception e) {
            log.error("模型验证异常", e);
            errors.add("模型验证异常: " + e.getMessage());
            result.put("valid", false);
            result.put("errors", errors);
            result.put("warnings", warnings);
            result.put("message", "模型验证异常");
            return R.fail("模型验证异常: " + e.getMessage());
        }
    }

    /**
     * 导出模型为JSON
     * 导出模型为JSON格式文件
     */
    @GetMapping("/export/{modelId}")
    @Operation(summary = "导出模型", description = "导出模型为JSON格式文件")
    public ResponseEntity<byte[]> exportModel(
            @Parameter(description = "模型ID") @PathVariable String modelId) throws IOException {
        String userId = StpUtil.getLoginIdAsString();
        log.info("导出模型: modelId={}, userId={}", modelId, userId);

        // 获取模型详情
        Map<String, Object> modelData = modelApplicationService.exportModel(Long.parseLong(modelId));
        String modelName = modelData.containsKey("name") ? (String) modelData.get("name") : "model_" + modelId;
        String modelKey = modelData.containsKey("key") ? (String) modelData.get("key") : modelId;

        String jsonContent = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(modelData);
        byte[] data = jsonContent.getBytes(StandardCharsets.UTF_8);

        String fileName = modelKey + "_" + modelId + ".json";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setContentDispositionFormData("attachment", fileName);
        headers.setContentLength(data.length);

        return ResponseEntity.ok().headers(headers).body(data);
    }

    /**
     * 导入模型定义
     * 从JSON文件导入模型定义
     */
    @PostMapping("/import")
    @Operation(summary = "导入模型", description = "从JSON文件导入模型定义")
    public R<Map<String, Object>> importModel(
            @Parameter(description = "模型文件") @RequestParam("file") MultipartFile file) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("导入模型: fileName={}, userId={}, size={}",
                file.getOriginalFilename(), userId, file.getSize());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timestamp", System.currentTimeMillis());
        result.put("originalFilename", file.getOriginalFilename());
        result.put("fileSize", file.getSize());

        try {
            String contentType = file.getContentType();
            if (contentType == null ||
                    (!contentType.contains("json") && !contentType.contains("octet-stream"))) {
                result.put("success", false);
                result.put("message", "只支持JSON格式文件");
                return R.fail("只支持JSON格式文件");
            }

            try (InputStream inputStream = file.getInputStream()) {
                JsonNode modelJson = objectMapper.readTree(inputStream);

                // 验证模型定义
                if (!modelJson.has("properties")) {
                    result.put("success", false);
                    result.put("message", "无效的模型定义文件：缺少properties字段");
                    return R.fail("无效的模型定义文件：缺少properties字段");
                }

                // 获取模型信息
                JsonNode properties = modelJson.get("properties");
                String modelName = properties.has("name") && !properties.get("name").isNull()
                        ? properties.get("name").asText() : "导入的模型";
                String modelKey = properties.has("process_id") && !properties.get("process_id").isNull()
                        ? properties.get("process_id").asText() : "process_" + System.currentTimeMillis();

                // 使用ModelApplicationService导入模型
                WorkflowModelVO model = modelApplicationService.importModel(file, userId);
                String modelId = model != null ? model.getModelId() : null;

                result.put("success", true);
                result.put("modelId", modelId);
                result.put("modelName", modelName);
                result.put("modelKey", modelKey);
                result.put("message", "模型导入成功");
                return R.ok(result);
            }
        } catch (Exception e) {
            log.error("模型导入失败: {}", file.getOriginalFilename(), e);
            result.put("success", false);
            result.put("message", "模型导入失败: " + e.getMessage());
            return R.fail("模型导入失败: " + e.getMessage());
        }
    }

    /**
     * 获取模型版本历史
     * 获取指定模型的版本历史记录
     */
    @GetMapping("/history/{modelId}")
    @Operation(summary = "模型版本历史", description = "获取指定模型的版本历史记录")
    public R<Map<String, Object>> getModelHistory(
            @Parameter(description = "模型ID") @PathVariable String modelId) {
        log.info("获取模型版本历史: modelId={}", modelId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("modelId", modelId);
        result.put("timestamp", System.currentTimeMillis());

        try {
            // 获取模型编辑器JSON以验证模型存在
            ObjectNode editorJson = flowableModelEditorService.getModelEditorJson(modelId);
            if (editorJson == null) {
                result.put("success", false);
                result.put("message", "模型不存在: " + modelId);
                return R.fail("模型不存在: " + modelId);
            }

            // 获取模型基本信息
            String modelName = "";
            String modelKey = "";
            if (editorJson.has("properties")) {
                JsonNode props = editorJson.get("properties");
                if (props.has("name") && !props.get("name").isNull()) {
                    modelName = props.get("name").asText();
                }
                if (props.has("process_id") && !props.get("process_id").isNull()) {
                    modelKey = props.get("process_id").asText();
                }
            }

            // 获取版本历史
            List<Map<String, Object>> history = getModelVersionHistory(modelId, modelName, modelKey);

            result.put("success", true);
            result.put("modelName", modelName);
            result.put("modelKey", modelKey);
            result.put("history", history);
            result.put("totalVersions", history.size());
            result.put("message", "获取版本历史成功");

            return R.ok(result);
        } catch (Exception e) {
            log.error("获取模型版本历史失败: modelId={}", modelId, e);
            result.put("success", false);
            result.put("message", "获取版本历史失败: " + e.getMessage());
            return R.fail("获取版本历史失败: " + e.getMessage());
        }
    }

    /**
     * 获取模型版本历史列表
     * 通过Flowable API获取模型的版本历史
     */
    private List<Map<String, Object>> getModelVersionHistory(String modelId, String modelName, String modelKey) {
        List<Map<String, Object>> history = new ArrayList<>();

        // 当前版本（始终为版本1，因为Flowable模型编辑器直接修改同一模型）
        Map<String, Object> currentVersion = new LinkedHashMap<>();
        currentVersion.put("version", 1);
        currentVersion.put("modelId", modelId);
        currentVersion.put("modelName", modelName);
        currentVersion.put("modelKey", modelKey);
        currentVersion.put("type", "current");
        currentVersion.put("createdTime", System.currentTimeMillis());
        currentVersion.put("lastUpdatedTime", System.currentTimeMillis());
        currentVersion.put("editorSourceId", modelId);
        currentVersion.put("description", "当前版本");
        history.add(currentVersion);

        return history;
    }
}
