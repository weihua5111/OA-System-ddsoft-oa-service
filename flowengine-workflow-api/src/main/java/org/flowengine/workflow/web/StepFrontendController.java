package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.OpinionApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceConfigService;
import org.flowengine.workflow.application.workflow.vo.OpinionFrontendVO;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.application.workflow.converter.OpinionFrontendConverter;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/step", "/step"})
@Tag(name = "审批意见(前端匹配)", description = "URL与前端保持一致")
@SaCheckLogin
public class StepFrontendController {

    private final OpinionApplicationService opinionApplicationService;
    private final OpinionFrontendConverter opinionFrontendConverter;
    // 拼接取数改走应用层后，本类不再需要 JdbcTemplate 与 ObjectMapper。
    // 原先 splicing 接口在本层用 JdbcTemplate 直查 fe_wf_step_setting_legacy，
    // 既越过分层，又因为主键传错而恒返回空（详见 splicing 方法注释）。
    private final ProcessInstanceConfigService processInstanceConfigService;

    // ==================== 步骤拼接配置（对齐旧前端 getFlowPJ） ====================
    /**
     * 读取流程实例生效步骤的拼接业务项列表，对齐旧前端 jiusys 的 getFlowPJ。
     *
     * <p>数据源：{@code fe_wf_step_setting_legacy.splicing_config}（PR #5 起 v3 表已 DROP）。</p>
     *
     * <p>：改为按 {@code instId + stepId} 取数，解析逻辑下沉到
     * {@code ProcessInstanceConfigService.getSplicingList}。
     * 原实现在本 Controller 里用 JdbcTemplate 直查，存在三个叠加缺陷导致恒返回空：
     * modelId 传的是 modelKey 而非 fe_wf_model.id、无 proc_version 谓词、
     * ORDER BY 排的是已废弃且为 NULL 的 version 列（PG 的 DESC 默认 NULLS FIRST，LIMIT 1 取到任意行）。
     * 同时移除了本层的 JdbcTemplate 依赖——api 层不该直接发 SQL。</p>
     */
    @GetMapping("/splicing")
    @Operation(summary = "获取步骤拼接业务项列表（对齐旧前端 getFlowPJ）")
    public R<Map<String, Object>> splicing(
            @Parameter(description = "流程实例ID")
            @RequestParam String instId,
            @Parameter(description = "步骤ID(BPMN nodeId)")
            @RequestParam(required = false) String stepId) {
        log.info("[splicing] instId={}, stepId={}", instId, stepId);
        List<Map<String, Object>> list = processInstanceConfigService.getSplicingList(instId, stepId);
        return R.ok(Map.of("splicingList", list));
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
            // 审批结果（1=同意 / 2=不同意），多选用逗号分隔
            @RequestParam(required = false) String approvalResult,
            // submit=主动提交意见（触发首次意见附加操作）；draft/空=暂存
            @RequestParam(required = false) String saveType) {
        log.info("添加审批意见: instId={}, stepId={}, userId={}", instId, stepId, userId);
        // 根因 —— LoginHelper.getUserId()/getUsername() 走的是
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
            // 把反射拿到的值赋给入参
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
        // 兜底用 LoginHelper（向前兼容旧 token extra 里有数据的情况）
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
        // 前端未传、且 LoginHelper 也拿不到时,userName 可能仍是 null/空串,
        // 落库会触发 fe_wf_opinion.user_name NOT NULL 约束。这里打 warn 便于追踪,
        // 真正的兜底由 OpinionApplicationService.addOpinion 完成(强制默认占位)。
        if (userName == null || userName.isBlank()) {
            log.warn("[addOpinion] 兜底后 userName 仍为空,后续 service 会写入占位符。instId={}, stepId={}, userId={}",
                    instId, stepId, userId);
        }
        Opinion po = opinionApplicationService.addOpinion(
                instId, stepId, content, userId, userName, opinionType, null, saveType);
        // 写入审批结果（1=同意 / 2=不同意）
        if (approvalResult != null && !approvalResult.isBlank()) {
            try {
                String first = approvalResult.split(",")[0].trim();
                Integer ar = Integer.parseInt(first);
                if (ar == 1 || ar == 2) {
                    // service 已写入库；重新读出以返回最新值给前端，避免 VO 仍带旧 approvalResult。
                    Opinion updated = opinionApplicationService.updateOpinionApprovalResult(po.getOpinionId(), ar);
                    if (updated != null) po = updated;
                }
            } catch (Exception e) {
                log.warn("解析 approvalResult 失败: raw={}, err={}", approvalResult, e.getMessage());
            }
        }
        // 用 OpinionFrontendVO 而不是 OpinionVO 返回，
        // 字段名严格对齐前端 FlowOpinionItem (username/startime/postime/...)。
        return R.ok(opinionFrontendConverter.toFrontendVO(po));
    }

    @PostMapping("/addopinion/json")
    @Operation(summary = "添加审批意见(JSON)")
    public R<Object> addOpinionJson(@RequestBody OpinionRequest request) {
        log.info("添加审批意见(JSON): instId={}, userId={}, hasAttachment={}",
                request.getInstId(), request.getUserId(),
                request.getAttachments() != null && !request.getAttachments().isBlank());
        // JSON 接口没有自动从 query 取 userId/userName，这里兜底取当前登录用户，
        // 与 /addopinion 行为对齐，避免 service 落库时 userName=null 触发 NOT NULL 约束。
        String resolvedUserId = request.getUserId();
        String resolvedUserName = request.getUserName();
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            } catch (Exception ignore) {
            }
        }
        if (resolvedUserName == null || resolvedUserName.isBlank()) {
            try {
                resolvedUserName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
            } catch (Exception ignore) {
            }
        }
        Opinion po = opinionApplicationService.addOpinion(
                request.getInstId(),
                request.getStepId(),
                request.getContent(),
                resolvedUserId,
                resolvedUserName,
                request.getOpinionType(),
                request.getAttachments(),
                request.getSaveType());
        // 写入审批结果（1=同意 / 2=不同意，多选用逗号分隔）
        if (request.getApprovalResult() != null && !request.getApprovalResult().isBlank()) {
            try {
                String first = request.getApprovalResult().split(",")[0].trim();
                Integer ar = Integer.parseInt(first);
                if (ar == 1 || ar == 2) {
                    // service 已写入库；重新读出以返回最新值给前端，避免 VO 仍带旧 approvalResult。
                    Opinion updated = opinionApplicationService.updateOpinionApprovalResult(po.getOpinionId(), ar);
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
                userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            } catch (Exception ignore) {
                // ignore
            }
        }
        boolean success = opinionApplicationService.updateOpinion(opinionId, content, userId);
        return success ? R.ok("success") : R.fail("operation failed");
    }

    @GetMapping("/deleteOpinion")
    @Operation(summary = "删除审批意见")
    public R<Void> deleteOpinion(
            @Parameter(description = "意见ID") @RequestParam String opinionId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("删除审批意见: opinionId={}, userId={}", opinionId, userId);
        if (userId == null || userId.isBlank()) {
            try {
                userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            } catch (Exception ignore) {
                // ignore
            }
        }
        boolean success = opinionApplicationService.deleteOpinion(opinionId, userId);
        return success ? R.ok("success") : R.fail("operation failed");
    }

    @GetMapping("/opinionsList")
    @Operation(summary = "获取意见列表")
    public R<List<OpinionFrontendVO>> getOpinionsList(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取意见列表: instId={}, stepId={}", instId, stepId);
        List<Opinion> poList;
        if (stepId != null && !stepId.isEmpty()) {
            // 原按 stepId 单查，instId 被丢弃 → 跨实例串意见。改用组合查询。
            poList = opinionApplicationService.getOpinionsByInstIdAndStepId(instId, stepId);
        } else {
            poList = opinionApplicationService.getOpinionsByInstId(instId);
        }
        // OpinionVO 字段名与前端 FlowOpinionItem 完全不同（userName vs username 等），
        // 必须用 OpinionFrontendConverter 转成前端能识别的字段。
        List<OpinionFrontendVO> voList = opinionFrontendConverter.toFrontendVOListFromDomain(poList);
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
        /** 意见附件 JSON 字符串 */
        private String attachments;
        /** 审批结果（1=同意 / 2=不同意，多选用逗号分隔） */
        private String approvalResult;
        /** submit=主动提交意见；draft/空=暂存 */
        private String saveType;
    }
}
