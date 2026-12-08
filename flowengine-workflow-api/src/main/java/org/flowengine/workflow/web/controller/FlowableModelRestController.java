package org.flowengine.workflow.web.controller;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.FlowableModelEditorService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.common.core.domain.R;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Flowable模型编辑器控制器 - 对应 flowsvc 的 FlowableModelRestController
 * 提供Flowable在线编辑器所需的REST接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/flowable/rest")
@Tag(name = "Flowable模型编辑器", description = "Flowable在线编辑器REST接口")
@SaCheckLogin
public class FlowableModelRestController {

    private final FlowableModelEditorService flowableModelEditorService;
    private final ObjectMapper objectMapper;

    /**
     * 获取模型编辑器JSON
     * 对应 flowsvc 的 GET /flowable/rest/models/{modelId}/editor/json
     */
    @GetMapping(value = "/models/{modelId}/editor/json", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "获取模型编辑器JSON", description = "获取模型的编辑器JSON数据")
    public ObjectNode getModelEditorJson(
            @Parameter(description = "模型ID") @PathVariable String modelId) {
        return flowableModelEditorService.getModelEditorJson(modelId);
    }

    /**
     * 保存模型编辑器JSON (PUT方法)
     * 对应 flowsvc 的 PUT /flowable/rest/models/{modelId}/editor/json
     * 新编辑器(bpmn.js)使用此接口
     */
    @PutMapping(value = "/models/{modelId}/editor/json", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "保存模型编辑器JSON", description = "保存模型的编辑器JSON数据(PUT方法)")
    public R<Void> saveModelEditorJsonPut(
            @Parameter(description = "模型ID") @PathVariable String modelId,
            // 【修复】Jackson 3.x 在 ObjectNode 上检测到 setAll(Map) 和 setAll(ObjectNode)
            // 两个 setter 冲突 (InvalidDefinitionException: Conflicting setter definitions)，
            // 直接 @RequestBody ObjectNode 也无法反序列化。最稳妥做法：用 Map<String, Object>
            // 接收，service 内部自行 stringify 回字符串入库。
            @RequestBody Map<String, Object> editorJson) {
        log.info("保存模型编辑器JSON(PUT): modelId={}", modelId);
        flowableModelEditorService.saveModelEditorJsonPut(modelId, editorJson);
        return R.ok("success");
    }

    /**
     * 保存模型编辑器JSON (POST方法，兼容旧编辑器)
     * 对应 flowsvc 的 POST /flowable/rest/models/{modelId}/editor/json
     * 旧编辑器(Flowable UI Modeler)使用此接口
     */
    @PostMapping(value = "/models/{modelId}/editor/json", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Operation(summary = "保存模型编辑器JSON(POST)", description = "保存模型的编辑器JSON数据(兼容旧编辑器)")
    public R<ObjectNode> saveModelEditorJsonPost(
            @Parameter(description = "模型ID") @PathVariable String modelId,
            @Parameter(description = "JSON内容") @RequestParam(value = "json_xml", required = false) String jsonXml,
            @Parameter(description = "模型名称") @RequestParam(value = "name", required = false) String name,
            @Parameter(description = "模型Key") @RequestParam(value = "key", required = false) String key,
            @Parameter(description = "描述") @RequestParam(value = "description", required = false) String description) {
        log.info("保存模型编辑器JSON(POST): modelId={}", modelId);
        return R.ok(flowableModelEditorService.saveModelEditorJsonPost(modelId, jsonXml, name, key, description));
    }

    /**
     * 发布模型
     * 对应 flowsvc 的 POST /flowable/rest/models/{modelId}/publish
     */
    @PostMapping("/models/{modelId}/publish")
    @Operation(summary = "发布模型", description = "将模型发布为流程定义")
    public R<ObjectNode> publishModel(
            @Parameter(description = "模型ID") @PathVariable String modelId) {
        log.info("发布模型: modelId={}", modelId);
        ObjectNode payload = flowableModelEditorService.publishModel(modelId);
        payload.put("publishedAt", LocalDateTime.now().toString());
        payload.put("editorType", "flowable-rest-compat");
        payload.put("version", "1");
        return R.ok(payload);
    }

    /**
     * 获取 BPMN Stencil Set（兼容旧编辑器）
     * 对齐j系统 /flowable/rest/stencil-sets/editor
     */
    @GetMapping(value = "/stencil-sets/editor", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "获取BPMN Stencil Set", description = "旧编辑器加载图元定义")
    public String getStencilSet() {
        return loadStencilSet("stencilset_bpmn.json", "static/editor-app/stencilset_bpmn.json", "BPMN");
    }

    /**
     * 获取 CMMN Stencil Set（兼容旧编辑器）
     * 对齐j系统 /flowable/rest/stencil-sets/cmmneditor
     */
    @GetMapping(value = "/stencil-sets/cmmneditor", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "获取CMMN Stencil Set", description = "旧编辑器加载CMMN图元定义")
    public String getCmmnStencilSet() {
        return loadStencilSet("stencilset_cmmn.json", "static/editor-app/stencilset_cmmn.json", "CMMN");
    }

    private String loadStencilSet(String primaryPath, String fallbackPath, String name) {
        try (InputStream primary = getClass().getClassLoader().getResourceAsStream(primaryPath)) {
            InputStream source = primary;
            if (source == null) {
                source = getClass().getClassLoader().getResourceAsStream(fallbackPath);
            }
            if (source == null) {
                throw new WorkflowBusinessException(name + " Stencil set file not found");
            }
            return StreamUtils.copyToString(source, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new WorkflowBusinessException("Failed to load " + name + " stencil set: " + e.getMessage());
        }
    }
}
