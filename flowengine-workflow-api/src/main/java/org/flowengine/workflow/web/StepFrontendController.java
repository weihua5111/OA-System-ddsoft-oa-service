package org.flowengine.workflow.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.OpinionApplicationService;
import org.flowengine.workflow.application.workflow.vo.OpinionFrontendVO;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.application.workflow.converter.OpinionFrontendConverter;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.common.result.R;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/step", "/step"})
@Tag(name = "审批意见(前端匹配)", description = "URL与前端保持一致")
public class StepFrontendController {

    private final OpinionApplicationService opinionApplicationService;
    private final OpinionFrontendConverter opinionFrontendConverter;
    /** 20260805-新增：splicing 读自 fe_wf_step_setting.splicing_config（refactor 后已存在列） */
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    // ==================== 步骤拼接配置（对齐旧前端 getFlowPJ） ====================
    /**
     * 读取某 step 的拼接业务项列表，对齐旧前端 jiusys 的 getFlowPJ。
     * <p>数据源：fe_wf_step_setting_legacy.splicing_config（PR #5 起 v3 表已 DROP）。
     */
    @GetMapping("/splicing")
    @Operation(summary = "获取步骤拼接业务项列表（对齐旧前端 getFlowPJ）")
    public R<Map<String, Object>> splicing(
            @Parameter(description = "模型ID(modelKey/definitionId)")
            @RequestParam(required = false) String modelId,
            @Parameter(description = "流程定义ID/模型ID")
            @RequestParam(required = false) String procId,
            @Parameter(description = "步骤ID(BPMN nodeId)")
            @RequestParam(required = false) String stepId) {
        // 取数主键优先 procId → modelId（前端通常两者一致）
        String pk = (procId != null && !procId.isBlank()) ? procId : modelId;
        if (pk == null || pk.isBlank() || stepId == null || stepId.isBlank()) {
            log.warn("[splicing] 缺参数 modelId/procId/stepId, modelId={}, procId={}, stepId={}", modelId, procId, stepId);
            return R.ok(Map.of("splicingList", Collections.emptyList()));
        }
        try {
            // PR #5 修复：读 fe_wf_step_setting_legacy（不是 v3 表也不是 fe_wf_step_setting）。
            // 仅读未删除的版本
            List<String> rows = jdbcTemplate.queryForList(
                "SELECT splicing_config FROM fe_wf_step_setting_legacy "
              + "WHERE model_id = ? AND step_id = ? AND del_flag = 0 "
              + "ORDER BY version DESC LIMIT 1",
                String.class, pk, stepId);
            if (rows.isEmpty() || rows.get(0) == null || rows.get(0).isBlank()) {
                log.info("[splicing] 无数据 pk={} stepId={}", pk, stepId);
                return R.ok(Map.of("splicingList", Collections.emptyList()));
            }
            String raw = rows.get(0);
            // splicing_config 形如 {"items":[...]} 或直接 [...]；统一抽出数组
            JsonNode node = objectMapper.readTree(raw);
            JsonNode arr;
            if (node.isArray()) {
                arr = node;
            } else if (node.isObject() && node.has("items") && node.get("items").isArray()) {
                arr = node.get("items");
            } else {
                // 不识别结构 → 空列表（不抛错，前端容错友好）
                log.warn("[splicing] splicing_config 结构未识别, pk={} stepId={}, rawHead={}",
                    pk, stepId, raw.length() > 80 ? raw.substring(0, 80) + "..." : raw);
                arr = objectMapper.createArrayNode();
            }
            List<Map<String, Object>> list = objectMapper.convertValue(arr,
                new TypeReference<List<Map<String, Object>>>() {});
            return R.ok(Map.of("splicingList", list));
        } catch (Exception e) {
            log.warn("[splicing] 读取失败 pk={} stepId={}, err={}", pk, stepId, e.getMessage());
            return R.ok(Map.of("splicingList", Collections.emptyList()));
        }
    }

    @GetMapping("/opinions")
    @Operation(summary = "获取意见列表（兼容旧）", description = "前端旧URL，无需修改")
    public R<List<OpinionFrontendVO>> opinions(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("意见列表(opinions): instId={}, stepId={}", instId, stepId);
        return getOpinionsList(instId, stepId);
    }

    @PostMapping("/addopinion")
    @Operation(summary = "添加审批意见")
    public R<Object> addOpinion(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "意见内容") @RequestParam String content,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId,
            @Parameter(description = "用户名") @RequestParam(required = false) String userName,
            @Parameter(description = "意见类型") @RequestParam(required = false, defaultValue = "approve") String opinionType,
            // 20260720-新增：审批结果（1=同意 / 2=不同意），多选用逗号分隔
            @RequestParam(required = false) String approvalResult) {
        log.info("添加审批意见: instId={}, stepId={}, userId={}", instId, stepId, userId);
        // 20260729-修复：根因 —— LoginHelper.getUserId()/getUsername() 走的是
        // StpUtil.getExtra() (token payload)，而 getLoginUser() 走的是 Redis 缓存。
        // 项目里 LoginHelper.getLoginUser() 能拿到完整数据（诊断日志显示 userId=1, userName=admin, nickname=超级Li），
        // 但 getUserId()/getUsername() 返回 null —— 因为 token extra 里没存这两个字段。
        // 因此 controller 里改用反射从 getLoginUser() 读 userId/username/nickname。
        try {
            Object lu = org.flowengine.common.satoken.utils.LoginHelper.getLoginUser();
            String luSummary = "null";
            String luUserId = null;
            String luUsername = null;
            String luNickname = null;
            if (lu != null) {
                try {
                    java.lang.reflect.Method getUserId = lu.getClass().getMethod("getUserId");
                    java.lang.reflect.Method getUsername = lu.getClass().getMethod("getUsername");
                    java.lang.reflect.Method getNickname = lu.getClass().getMethod("getNickname");
                    luUserId = String.valueOf(getUserId.invoke(lu));
                    luUsername = String.valueOf(getUsername.invoke(lu));
                    luNickname = String.valueOf(getNickname.invoke(lu));
                    luSummary = luUserId + "/" + luUsername + "/" + luNickname;
                } catch (Exception ignore) {
                    luSummary = lu.getClass().getSimpleName() + "(反射失败)";
                }
            }
            log.info("[addOpinion-diag] LoginHelper.getUserId()={}, getUsername()={}, getLoginUser()={}",
                org.flowengine.common.satoken.utils.LoginHelper.getUserId(),
                org.flowengine.common.satoken.utils.LoginHelper.getUsername(),
                luSummary);
            // 20260729-修复：把反射拿到的值赋给入参
            if ((userId == null || userId.isBlank()) && luUserId != null && !"null".equals(luUserId)) {
                userId = luUserId;
            }
            if ((userName == null || userName.isBlank()) && luNickname != null && !"null".equals(luNickname)) {
                userName = luNickname;
            } else if ((userName == null || userName.isBlank()) && luUsername != null && !"null".equals(luUsername)) {
                userName = luUsername;
            }
        } catch (Exception e) {
            log.warn("[addOpinion-diag] LoginHelper 读取异常: {}", e.getMessage());
        }
        // 20260720-修复：兜底用 LoginHelper（向前兼容旧 token extra 里有数据的情况）
        if (userId == null || userId.isBlank()) {
            try {
                Object uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
                if (uid != null) {
                    userId = String.valueOf(uid);
                }
            } catch (Exception ignore) {
            }
        }
        if (userName == null || userName.isBlank()) {
            try {
                String un = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
                if (un != null && !un.isBlank()) {
                    userName = un;
                } else {
                    String nn = org.flowengine.common.satoken.utils.LoginHelper.getNickName();
                    if (nn != null && !nn.isBlank()) {
                        userName = nn;
                    }
                }
            } catch (Exception ignore) {
            }
        }
        // 20260729-修复：前端未传、且 LoginHelper 也拿不到时,userName 可能仍是 null/空串,
        // 落库会触发 fe_wf_opinion.user_name NOT NULL 约束。这里打 warn 便于追踪,
        // 真正的兜底由 OpinionApplicationService.addOpinion 完成(强制默认占位)。
        if (userName == null || userName.isBlank()) {
            log.warn("[addOpinion] 兜底后 userName 仍为空,后续 service 会写入占位符。instId={}, stepId={}, userId={}",
                    instId, stepId, userId);
        }
        OpinionPO po = opinionApplicationService.addOpinion(instId, stepId, content, userId, userName, opinionType);
        // 20260720-新增：写入审批结果（1=同意 / 2=不同意）
        if (approvalResult != null && !approvalResult.isBlank()) {
            try {
                String first = approvalResult.split(",")[0].trim();
                Integer ar = Integer.parseInt(first);
                if (ar == 1 || ar == 2) {
                    // 20260721-修复：service 已写入库；重新读出以返回最新值给前端，避免 VO 仍带旧 approvalResult。
                    OpinionPO updated = opinionApplicationService.updateOpinionApprovalResult(po.getOpinionId(), ar);
                    if (updated != null) po = updated;
                }
            } catch (Exception e) {
                log.warn("解析 approvalResult 失败: raw={}, err={}", approvalResult, e.getMessage());
            }
        }
        // 20260729-修复：用 OpinionFrontendVO 而不是 OpinionVO 返回，
        // 字段名严格对齐前端 FlowOpinionItem (username/startime/postime/...)。
        return R.ok(opinionFrontendConverter.toFrontendVO(po));
    }

    @PostMapping("/addopinion/json")
    @Operation(summary = "添加审批意见(JSON)")
    public R<Object> addOpinionJson(@RequestBody OpinionRequest request) {
        log.info("添加审批意见(JSON): instId={}, userId={}, hasAttachment={}",
                request.getInstId(), request.getUserId(),
                request.getAttachments() != null && !request.getAttachments().isBlank());
        // 20260729-修复：JSON 接口没有自动从 query 取 userId/userName，这里兜底取当前登录用户，
        // 与 /addopinion 行为对齐，避免 service 落库时 userName=null 触发 NOT NULL 约束。
        String resolvedUserId = request.getUserId();
        String resolvedUserName = request.getUserName();
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
            } catch (Exception ignore) {
            }
        }
        if (resolvedUserName == null || resolvedUserName.isBlank()) {
            try {
                resolvedUserName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
            } catch (Exception ignore) {
            }
        }
        OpinionPO po = opinionApplicationService.addOpinion(
                request.getInstId(),
                request.getStepId(),
                request.getContent(),
                resolvedUserId,
                resolvedUserName,
                request.getOpinionType(),
                request.getAttachments());
        // 20260720-新增：写入审批结果（1=同意 / 2=不同意，多选用逗号分隔）
        if (request.getApprovalResult() != null && !request.getApprovalResult().isBlank()) {
            try {
                String first = request.getApprovalResult().split(",")[0].trim();
                Integer ar = Integer.parseInt(first);
                if (ar == 1 || ar == 2) {
                    // 20260721-修复：service 已写入库；重新读出以返回最新值给前端，避免 VO 仍带旧 approvalResult。
                    OpinionPO updated = opinionApplicationService.updateOpinionApprovalResult(po.getOpinionId(), ar);
                    if (updated != null) po = updated;
                }
            } catch (Exception e) {
                log.warn("解析 approvalResult 失败: raw={}, err={}", request.getApprovalResult(), e.getMessage());
            }
        }
        return R.ok(opinionFrontendConverter.toFrontendVO(po));
    }

    @PostMapping("/updateeOpinion")
    @Operation(summary = "更新审批意见")
    public R<Void> updateOpinion(
            @Parameter(description = "意见ID") @RequestParam String opinionId,
            @Parameter(description = "意见内容") @RequestParam String content,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("更新审批意见: opinionId={}, userId={}", opinionId, userId);
        if (userId == null || userId.isBlank()) {
            try {
                userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
            } catch (Exception ignore) {
                // ignore
            }
        }
        boolean success = opinionApplicationService.updateOpinion(opinionId, content, userId);
        return success ? R.ok() : R.fail();
    }

    @GetMapping("/deleteOpinion")
    @Operation(summary = "删除审批意见")
    public R<Void> deleteOpinion(
            @Parameter(description = "意见ID") @RequestParam String opinionId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("删除审批意见: opinionId={}, userId={}", opinionId, userId);
        if (userId == null || userId.isBlank()) {
            try {
                userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
            } catch (Exception ignore) {
                // ignore
            }
        }
        boolean success = opinionApplicationService.deleteOpinion(opinionId, userId);
        return success ? R.ok() : R.fail();
    }

    @GetMapping("/opinionsList")
    @Operation(summary = "获取意见列表")
    public R<List<OpinionFrontendVO>> getOpinionsList(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取意见列表: instId={}, stepId={}", instId, stepId);
        List<OpinionPO> poList;
        if (stepId != null && !stepId.isEmpty()) {
            poList = opinionApplicationService.getOpinionsByStepId(stepId);
        } else {
            poList = opinionApplicationService.getOpinionsByInstId(instId);
        }
        // 20260729-修复：OpinionVO 字段名与前端 FlowOpinionItem 完全不同（userName vs username 等），
        // 必须用 OpinionFrontendConverter 转成前端能识别的字段。
        List<OpinionFrontendVO> voList = opinionFrontendConverter.toFrontendVOList(poList);
        return R.ok(voList);
    }

    @lombok.Data
    public static class OpinionRequest {
        private String instId;
        private String stepId;
        private String content;
        private String userId;
        private String userName;
        private String opinionType;
        /** 20260720-新增：意见附件 JSON 字符串 */
        private String attachments;
        /** 20260720-新增：审批结果（1=同意 / 2=不同意，多选用逗号分隔） */
        private String approvalResult;
    }
}
