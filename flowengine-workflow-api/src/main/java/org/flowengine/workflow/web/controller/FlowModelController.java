package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.model.FlowModelApplicationService;
import org.flowengine.workflow.application.model.dto.FlowModelDTO;
import org.flowengine.workflow.application.model.dto.FlowModelVersionDTO;
import org.flowengine.workflow.application.model.dto.ModelOpLogDTO;
import org.flowengine.workflow.application.model.dto.ModelOpLogQueryDTO;
import org.flowengine.workflow.application.model.request.FlowModelXmlRequest;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.excel.utils.ExcelUtil;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowengine.common.result.R;
import org.flowengine.system.service.ISysOssService;
import org.flowable.engine.RepositoryService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 流程模型设计 Controller
 * API前缀: /flow/model
 *
 * <p>注意：所有路径里的 id 参数都声明为 String，原因是 fe_wf_model.id 是 19 位 Long，
 * 超过 JS Number 的安全精度（2^53 = 9007199254740992），前端 axios 解析 JSON 时
 * 会把字符串 id 强制转成 Number 导致末位漂移（例如 2065119089227857921 → 2065119089227858000）。
 * 服务端始终用 String 接，再用 {@link ModelIdResolver} 解析为 Long，避免精度丢失。</p>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/flow/model")
@RequiredArgsConstructor
@Tag(name = "流程模型设计", description = "BPMN流程模型设计相关接口")
public class FlowModelController {

    private final FlowModelApplicationService flowModelApplicationService;
    private final RepositoryService repositoryService;
    private final WorkflowModelMapper workflowModelMapper;
    private final FlowableEngineService flowableEngineService;
    private final ObjectMapper objectMapper;
    private final ISysOssService ossService;

    private Long resolve(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        String s = id.trim();

        // 分支1: 纯数字 → 当作 fe_wf_model.id
        if (s.matches("^[0-9]+$")) {
            try {
                Long directId = Long.parseLong(s);
                WorkflowModelPO model = workflowModelMapper.selectById(directId);
                if (model != null) {
                    return directId;
                }
                // 找不到，尝试当 deploymentId 查（含已删除，用于删除操作兜底）
                String category = flowableEngineService.getDeploymentCategory(s);
                if (category != null && !category.isBlank() && !category.startsWith("http")) {
                    WorkflowModelPO byKey = workflowModelMapper.selectByModelKeyIncludeDeleted(category);
                    if (byKey != null) {
                        return byKey.getId();
                    }
                }
                return null;
            } catch (NumberFormatException e) {
                return null;
            }
        }

        // 分支2: 包含冒号 → procdefId "modelKey:version:xxx"
        if (s.contains(":")) {
            String modelKey = s.split(":")[0];
            try {
                org.flowable.engine.repository.ProcessDefinition def = repositoryService
                        .createProcessDefinitionQuery()
                        .processDefinitionId(s)
                        .singleResult();
                if (def != null) {
                    String deploymentId = def.getDeploymentId();
                    String category = flowableEngineService.getDeploymentCategory(deploymentId);
                    if (category != null && !category.isBlank() && !category.startsWith("http")) {
                        WorkflowModelPO byKey = workflowModelMapper.selectByModelKeyIncludeDeleted(category);
                        if (byKey != null) {
                            return byKey.getId();
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            // procdef查不到或异常 → 直接用modelKey查（含已删除，用于删除操作兜底解析）
            WorkflowModelPO byKey = workflowModelMapper.selectByModelKeyIncludeDeleted(modelKey);
            if (byKey != null) {
                return byKey.getId();
            }
        }

        // 分支3: 当modelKey直接查（含已删除，用于兜底解析）
        WorkflowModelPO direct = workflowModelMapper.selectByModelKeyIncludeDeleted(s);
        if (direct != null) {
            return direct.getId();
        }

        log.warn("[resolve] 无法解析 modelId: '{}', 返回null", id);
        return null;
    }

    // ==================== 图片附件 ossId ↔ URL 转换工具 ====================

    /**
     * ossId 字段值可能是：
     *   1. ossId 纯数字字符串 → 本身即 ossId
     *   2. /resource/oss/download/{ossId} → 提取末尾数字
     *   3. 包含 ossId=xxx 的 URL 参数 → 提取等号后数字
     * 返回 null 表示无效值（非数字），直接用原始值
     */
    private Long parseOssId(String fieldValue) {
        if (fieldValue == null || fieldValue.isBlank()) {
            return null;
        }
        String s = fieldValue.trim();

        // 分支1: 纯数字 → 当作 ossId
        if (s.matches("^[0-9]+$")) {
            return Long.parseLong(s);
        }

        // 分支2: /resource/oss/download/{id} → 提取末尾数字
        if (s.contains("/resource/oss/download/")) {
            String numPart = s.substring(s.lastIndexOf('/') + 1);
            if (numPart.matches("^[0-9]+$")) {
                return Long.parseLong(numPart);
            }
        }

        // 分支3: 包含 ossId=xxx → 提取等号后数字
        if (s.contains("ossId=")) {
            int eqIdx = s.indexOf("ossId=");
            String numPart = s.substring(eqIdx + 6).split("[^0-9]")[0];
            if (!numPart.isEmpty()) {
                return Long.parseLong(numPart);
            }
        }

        // 无法解析，返回 null（保留原值给业务逻辑判断）
        return null;
    }

    /**
     * 将 ossId 转为可访问的 URL（私有桶自动生成 120s 预签名）
     */
    private String resolveOssUrl(String fieldValue) {
        Long ossId = parseOssId(fieldValue);
        if (ossId == null) {
            // 无法解析ossId时，尝试原样返回（可能是外部直链）
            return fieldValue;
        }
        try {
            // selectUrlByIds 内部会做 private 桶 120s 预签名处理
            String url = ossService.selectUrlByIds(String.valueOf(ossId));
            return (url != null && !url.isBlank()) ? url : fieldValue;
        } catch (Exception e) {
            log.warn("[resolveOssUrl] ossId={} 转URL失败: {}", ossId, e.getMessage());
            return fieldValue;
        }
    }

    /**
     * 单个字段 ossId→URL 转换
     */
    private void enrichImageUrl(FlowModelDTO dto, java.util.function.Supplier<String> getter, java.util.function.Consumer<String> setter) {
        String raw = getter.get();
        if (raw == null || raw.isBlank()) return;
        String resolved = resolveOssUrl(raw);
        setter.accept(resolved);
    }

    /**
     * 多图字段 ossId→URL 转换（逗号分隔多个 ossId）
     */
    private void enrichImageUrls(FlowModelDTO dto, java.util.function.Supplier<String> getter, java.util.function.Consumer<String> setter) {
        String raw = getter.get();
        if (raw == null || raw.isBlank()) return;
        String[] parts = raw.split(",");
        StringBuilder resolved = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            if (i > 0) resolved.append(',');
            resolved.append(resolveOssUrl(part));
        }
        setter.accept(resolved.toString());
    }

    /**
     * 对 FlowModelDTO 的图片字段批量做 ossId→URL 转换（查询返回前调用）
     */
    private void enrichImageUrls(FlowModelDTO dto) {
        enrichImageUrl(dto, () -> dto.getCover(), dto::setCover);
        enrichImageUrl(dto, () -> dto.getCreateImage(), dto::setCreateImage);
        enrichImageUrls(dto, () -> dto.getPreview(), dto::setPreview);
    }

    /**
     * 对列表中每个 DTO 批量做图片字段转换
     */
    private void enrichImageUrls(PageResult<FlowModelDTO> pageResult) {
        if (pageResult == null || pageResult.getList() == null) return;
        pageResult.getList().forEach(this::enrichImageUrls);
    }

    /**
     * 获取模型列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取模型列表", description = "分页获取流程模型列表")
    @SaCheckPermission("flow:model:list")
    public R<PageResult<FlowModelDTO>> list(
            @Parameter(description = "模型名称") @RequestParam(required = false) String name,
            @Parameter(description = "分类ID") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer size) {
        PageResult<FlowModelDTO> result = flowModelApplicationService.list(name, categoryId, page, size);
        enrichImageUrls(result);
        return R.ok(result);
    }

    /**
     * 获取模型详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取模型详情", description = "根据ID获取模型详细信息")
    @SaCheckPermission("flow:model:query")
    public R<FlowModelDTO> getById(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long modelId = resolve(id);
        if (modelId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        FlowModelDTO dto = flowModelApplicationService.getById(modelId);
        if (dto == null) {
            return R.fail("模型不存在: " + id);
        }
        enrichImageUrls(dto);
        return R.ok(dto);
    }

    /**
     * 获取模型XML
     */
    @GetMapping("/{id}/xml")
    @Operation(summary = "获取模型XML", description = "获取BPMN XML内容")
    @SaCheckPermission("flow:model:query")
    public R<String> getModelXml(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long modelId = resolve(id);
        if (modelId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        String xml = flowModelApplicationService.getModelXml(modelId);
        return new R<>(R.SUCCESS_CODE, "success", xml);
    }

    /**
     * 保存模型XML
     */
    @PutMapping("/{id}/xml")
    @Operation(summary = "保存模型XML", description = "保存模型的BPMN XML内容")
    @SaCheckPermission("flow:model:edit")
    public R<Void> saveXml(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id,
            @Valid @RequestBody FlowModelXmlRequest request) {
        flowModelApplicationService.saveXml(resolve(id), request);
        return R.ok();
    }

    /**
     * 保存流程步骤缓存
     * <p>
     * 由前端 bpmn-editor 保存时同步调用，将提取的步骤列表写入 fe_wf_model.model_step_json。
     */
    @PostMapping("/{id}/steps")
    @Operation(summary = "保存流程步骤缓存", description = "前端保存流程时同步提取并缓存步骤信息")
    @SaCheckPermission("flow:model:edit")
    public R<Void> saveSteps(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id,
            @RequestBody Map<String, Object> body) {
        Long modelId = resolve(id);
        if (modelId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        try {
            String stepsJson = objectMapper.writeValueAsString(body.get("steps"));
            flowModelApplicationService.saveStepsCache(modelId, stepsJson);
            return R.ok();
        } catch (Exception e) {
            log.error("保存步骤缓存失败: id={}", id, e);
            return R.fail("保存步骤缓存失败: " + e.getMessage());
        }
    }

    /**
     * 获取流程步骤缓存
     * <p>
     * ProcessDefSet 优先读取，避免重复解析 XML。返回 null 表示没有缓存，调用方应回退解析 XML。
     */
    @GetMapping("/{id}/steps")
    @Operation(summary = "获取流程步骤缓存", description = "ProcessDefSet 优先读取，避免重复解析 XML")
    @SaCheckPermission("flow:model:query")
    public R<Object> getSteps(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long modelId = resolve(id);
        if (modelId == null) {
            return R.fail("无法解析模型ID: " + id);
        }
        List<?> steps = flowModelApplicationService.getStepsCache(modelId);
        return R.ok(steps);
    }

    private String simpleExtract(String json, String field) {
        if (json == null) return "<null>";
        int idx = json.indexOf("\"" + field + "\"");
        if (idx < 0) return "<missing>";
        int colon = json.indexOf(':', idx);
        if (colon < 0) return "<parse-err>";
        int q1 = json.indexOf('"', colon + 1);
        if (q1 < 0) return "<parse-err>";
        int q2 = json.indexOf('"', q1 + 1);
        if (q2 < 0) return "<parse-err>";
        return json.substring(q1 + 1, q2);
    }

    /**
     * 部署模型
     */
    @PostMapping("/{id}/deploy")
    @Operation(summary = "部署模型", description = "将模型部署为流程定义")
    @SaCheckPermission("flow:model:deploy")
    public R<?> deploy(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        return R.ok(flowModelApplicationService.deployWithInfo(resolve(id)));
    }

    /**
     * 删除模型
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除模型", description = "删除指定的流程模型")
    @SaCheckPermission("flow:model:remove")
    public R<Void> delete(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        flowModelApplicationService.delete(resolve(id));
        return R.ok();
    }

    @GetMapping("/_resolve/{id}")
    @Operation(summary = "测试 modelId 解析")
    public R<String> testResolve(@PathVariable String id) {
        Long modelId = resolve(id);
        return R.ok("input=" + id + " → modelId=" + modelId);
    }

    /**
     * 获取版本历史
     */
    @GetMapping("/{id}/versions")
    @Operation(summary = "获取版本历史", description = "获取模型的所有版本")
    @SaCheckPermission("flow:model:query")
    public R<List<FlowModelVersionDTO>> getVersions(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        return R.ok(flowModelApplicationService.getVersions(resolve(id)));
    }

    /**
     * 另存为新版本
     * <p>
     * 基于旧模型数据创建新 fe_wf_model 记录，version 在旧版本基础上 +1。
     * 简化版：不维护历史版本表，按时间戳 + 后缀区分。
     */
    @PostMapping("/{id}/save-as")
    @Operation(summary = "另存为新版本", description = "将当前模型另存为一个新版本")
    @SaCheckPermission("flow:model:add")
    public R<org.flowengine.workflow.application.model.dto.FlowModelDTO> saveAs(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id,
            @RequestBody Map<String, String> body) {
        String xml = body == null ? null : body.get("xml");
        String name = body == null ? null : body.get("name");
        FlowModelDTO dto = flowModelApplicationService.saveAsNewVersion(resolve(id), xml, name);
        if (dto != null) enrichImageUrls(dto);
        return R.ok(dto);
    }

    /**
     * 获取指定版本的 BPMN XML
     * <p>
     * 简化版：暂不支持历史版本，按 modelId 直接返回当前 bpmn_xml。
     */
    @GetMapping("/{id}/versions/{version}/xml")
    @Operation(summary = "获取指定版本 XML", description = "按 version 取 BPMN XML（同行版本或发布快照；不存在则报错）")
    @SaCheckPermission("flow:model:query")
    public R<String> getVersionXml(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id,
            @Parameter(description = "版本号") @PathVariable Integer version) {
        return R.ok(flowModelApplicationService.getVersionXml(resolve(id), version));
    }

    /**
     * 恢复已删除的模型
     */
    @GetMapping("/{id}/restore")
    @Operation(summary = "恢复已删除的模型", description = "将 del_flag=1 的模型恢复为正常状态")
    @SaCheckPermission("flow:model:edit")
    public R<org.flowengine.workflow.application.model.dto.FlowModelDTO> restore(
            @Parameter(description = "模型ID（兼容 Long/procdefId/deploymentId）") @PathVariable String id) {
        Long modelId = resolve(id);
        FlowModelDTO dto = flowModelApplicationService.restoreModel(modelId);
        if (dto != null) enrichImageUrls(dto);
        return R.ok(dto);
    }

    // ==================== 彻底删除 ====================

    /**
     * 彻底删除模型（物理删除，仅管理员可操作）
     */
    @DeleteMapping("/{id}/purge")
    @Operation(summary = "彻底删除模型（物理删除）", description = "将模型从数据库中彻底删除，仅能删除已逻辑删除的模型")
    @SaCheckPermission("flow:model:purge")
    public R<?> purge(
            @Parameter(description = "模型ID") @PathVariable String id,
            HttpServletRequest request) {
        Long modelId = resolve(id);
        Long operatorId = LoginHelper.getUserId();
        String operatorName = LoginHelper.getUsername();
        String operateIp = getClientIp(request);
        flowModelApplicationService.purgeModel(modelId, operatorId, operatorName, operateIp);
        return R.ok();
    }

    // ==================== 操作日志 ====================

    /**
     * 查询模型操作日志（分页）
     */
    @GetMapping("/op-log/page")
    @Operation(summary = "查询模型操作日志（分页）")
    @SaCheckPermission("flow:model:query")
    public R<?> getOpLogPage(
            @Parameter(description = "关键字（模型名称/Key/操作人）") @RequestParam(required = false) String keyword,
            @Parameter(description = "操作类型") @RequestParam(required = false) String operation,
            @Parameter(description = "开始时间") @RequestParam(required = false) LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) LocalDateTime endTime,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页条数") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        PageResult<ModelOpLogDTO> result = flowModelApplicationService.listOpLogs(
                keyword, operation, startTime, endTime, pageNum, pageSize);
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("list", result.getList());
        payload.put("total", result.getTotal());
        payload.put("pageNum", pageNum);
        payload.put("pageSize", pageSize);
        return R.ok(payload);
    }

    /**
     * 导出模型操作日志
     */
    @GetMapping("/op-log/export")
    @Operation(summary = "导出模型操作日志")
    @SaCheckPermission("flow:model:query")
    public void exportOpLog(
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "操作类型") @RequestParam(required = false) String operation,
            @Parameter(description = "开始时间") @RequestParam(required = false) LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) LocalDateTime endTime,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        List<ModelOpLogDTO> list = flowModelApplicationService.exportOpLogs(
                keyword, operation, startTime, endTime);
        String filename = URLEncoder.encode("流程模型操作日志", StandardCharsets.UTF_8) + ".xlsx";
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=" + filename);
        ExcelUtil.exportExcel(list, "操作日志", ModelOpLogDTO.class, response.getOutputStream());
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}