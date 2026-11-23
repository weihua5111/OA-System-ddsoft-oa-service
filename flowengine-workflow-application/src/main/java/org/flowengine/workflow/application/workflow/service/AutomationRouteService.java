package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessInstanceDraftMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstanceDraftPO;
import org.springframework.stereotype.Service;

/**
 * 20261121-chenweihua：D2 步骤"自动化条件"（automation_config.processRouterInitConfig）
 * 运行时求值与路由决策。
 *
 * <p>此前 automation_config 只做存取回显，运行时完全不消费，配置的条件分支不生效。
 * 本服务把配置真正落到提交链路上：
 * <ul>
 *   <li><b>条件求值</b>：conditionList 内全部条件按 AND 组合（全部满足为真）。
 *       左值 = 表单字段值（fe_wf_instance_draft 暂存行，扁平 {fieldId:value}，
 *       详情页提交前经 /workflow/formdata/save 落库）；
 *       右值按 valType 取：fixedVal=固定值 / formComponent=另一步骤的表单字段值。
 *       运算符对齐 ProcessRouterPanel.vue：GT/GTE/LT/LTE/EQ/NEQ/BETWEEN，
 *       两侧均可解析为数字时按数值比较，否则按字符串比较。</li>
 *   <li><b>结果分派</b>：全真取 resultTrue，否则取 resultFalse，按 submitType 分派：
 *       nextStep=定向跳转下一步（completeTask 在引擎推进后用 changeState 校正）；
 *       ccUser=追加抄送人（并入提交变量 ccUserIds，由 triggerStepCc 落库发通知）；
 *       noticeUser=给指定用户发流程通知。</li>
 *   <li><b>条件不满足拦截</b>：resultFalse.isErrorMsg=true 时禁止提交，
 *       提示条件行配置的 errorMsg。</li>
 * </ul>
 *
 * <p>暂不支持（配置了会记录 WARN 并按"无自动化配置"处理，不阻断提交）：
 * cellVal 单元格取值、startPro 触发子流程、resultFieldList 字段回填、
 * opinionExpression 意见表达式、autoApproval 自动审批。
 *
 * <p>配置经 {@link StepSettingDocLocator} 读取（启动快照优先，legacy 表回退）。
 * 求值发生在 completeTask 引擎推进之前（表单数据此时已暂存落库）；
 * getNextSteps 也做一次 best-effort 求值用于前端展示过滤，提交时以本服务再求值为准。
 *
 * <p>事务：本类方法全部加入调用方既有事务，不另开事务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AutomationRouteService {

    private final StepSettingDocLocator stepSettingDocLocator;
    private final ObjectMapper objectMapper;
    private final ProcessInstanceDraftMapper processInstanceDraftMapper;
    private final InstInfoMapper instInfoMapper;
    private final NotificationApplicationService notificationApplicationService;

    /** 路由决策结果（字段为 null 表示无对应动作） */
    public static class RouteDecision {
        /** submitType=nextStep：定向跳转的目标步骤ID */
        public String nextStepId;
        /** submitType=ccUser：追加抄送人（逗号分隔 userId） */
        public String ccUserIds;
        /** submitType=noticeUser：通知用户（逗号分隔 userId） */
        public String noticeUserIds;
        /** resultFalse.isErrorMsg=true：条件不满足，禁止提交 */
        public boolean blockSubmit;
        /** blockSubmit 时的提示文案 */
        public String errorMsg;
    }

    /**
     * 求值当前步骤的自动化条件，返回路由决策。
     * 无配置 / 解析失败 / 条件列表为空 → 返回 null（调用方按默认流程走）。
     *
     * @param instId        流程实例ID
     * @param currentStepId 当前步骤ID（条件未指定 stepId 时的默认取值步骤）
     */
    public RouteDecision decide(String instId, String currentStepId) {
        if (instId == null || currentStepId == null) {
            return null;
        }
        try {
            String json = stepSettingDocLocator.getConfigJson(instId, currentStepId, "automationConfig");
            if (json == null || json.isBlank()) {
                return null;
            }
            JsonNode routers = objectMapper.readTree(json).path("processRouterInitConfig");
            if (!routers.isArray()) {
                return null;
            }
            // 取第一条含有效条件的路由配置（面板按单组条件使用；多组时以首组为准）
            for (JsonNode router : routers) {
                JsonNode conditions = router.path("conditionList");
                if (!conditions.isArray() || conditions.isEmpty()) {
                    continue;
                }
                return evaluateRouter(instId, currentStepId, router, conditions);
            }
        } catch (Exception e) {
            log.warn("[自动化条件] 求值失败，按默认流程处理: instId={}, stepId={}, err={}",
                    instId, currentStepId, e.getMessage());
        }
        return null;
    }

    /** 对单组路由配置求值并按 submitType 生成决策 */
    private RouteDecision evaluateRouter(String instId, String currentStepId,
                                         JsonNode router, JsonNode conditions) {
        // 同一实例的表单暂存数据只读一次（多条件可能引用多个步骤的表单字段）
        Map<String, JsonNode> formDataCache = new HashMap<>();
        boolean allTrue = true;
        String firstErrorMsg = null;
        for (JsonNode cond : conditions) {
            // 跳过未配置字段的空条件行（面板初始默认行）
            if (cond.path("formFieldId").asText("").isBlank()) {
                continue;
            }
            if (!evaluateCondition(instId, currentStepId, cond, formDataCache)) {
                allTrue = false;
                if (firstErrorMsg == null && !cond.path("errorMsg").asText("").isBlank()) {
                    firstErrorMsg = cond.path("errorMsg").asText();
                }
            }
        }
        JsonNode result = router.path(allTrue ? "resultTrue" : "resultFalse");
        RouteDecision d = new RouteDecision();
        // 条件不满足且配置了"提示错误"→ 拦截提交
        if (!allTrue && result.path("isErrorMsg").asBoolean(false)) {
            d.blockSubmit = true;
            d.errorMsg = firstErrorMsg != null ? firstErrorMsg : "不满足步骤自动化条件，禁止提交";
            return d;
        }
        String submitType = result.path("submitType").asText("nextStep");
        switch (submitType) {
            case "nextStep":
                d.nextStepId = trimToNull(result.path("nextStepId").asText(""));
                break;
            case "ccUser":
                d.ccUserIds = trimToNull(result.path("ccUserId").asText(""));
                break;
            case "noticeUser":
                d.noticeUserIds = trimToNull(result.path("noticeUserId").asText(""));
                break;
            case "startPro":
                log.warn("[自动化条件] startPro（触发子流程）暂不支持，按默认流程处理: instId={}, stepId={}",
                        instId, currentStepId);
                break;
            default:
                log.warn("[自动化条件] 未知 submitType={}，按默认流程处理", submitType);
        }
        log.info("[自动化条件] 求值完成: instId={}, stepId={}, allTrue={}, submitType={}, nextStepId={}",
                instId, currentStepId, allTrue, submitType, d.nextStepId);
        return d;
    }

    /** 单条件求值：左值(步骤表单字段) operator 右值(固定值/另一表单字段) */
    private boolean evaluateCondition(String instId, String currentStepId,
                                      JsonNode cond, Map<String, JsonNode> cache) {
        String leftStepId = cond.path("stepId").asText("");
        if (leftStepId.isBlank()) {
            leftStepId = currentStepId;
        }
        String left = fieldValue(instId, leftStepId, cond.path("formFieldId").asText(""), cache);
        String operator = cond.path("operator").asText("EQ");
        String valType = cond.path("valType").asText("fixedVal");

        String rightOne;
        String rightTwo;
        if ("formComponent".equals(valType)) {
            // 右值取另一步骤的表单字段（BETWEEN 时两个边界各取一个字段）
            rightOne = fieldValue(instId, cond.path("stepIdOne").asText(""),
                    cond.path("formFieldIdOne").asText(""), cache);
            rightTwo = fieldValue(instId, cond.path("stepIdTwo").asText(""),
                    cond.path("formFieldIdTwo").asText(""), cache);
        } else if ("fixedVal".equals(valType)) {
            rightOne = cond.path("fixedValOne").asText("");
            rightTwo = cond.path("fixedValTwo").asText("");
        } else {
            // cellVal（单元格取值）暂不支持：条件按不满足处理
            log.warn("[自动化条件] valType={} 暂不支持，条件按不满足处理: instId={}", valType, instId);
            return false;
        }
        return compare(operator, left, rightOne, rightTwo);
    }

    /**
     * 运算符求值（命名对齐 ProcessRouterPanel.vue：GT/GTE/LT/LTE/EQ/NEQ/BETWEEN）。
     * 左值为空（字段未填）→ 条件不满足；两侧均可解析为数字时按数值比较，否则按字符串比较。
     */
    private static boolean compare(String operator, String left, String one, String two) {
        if (left == null || left.isBlank()) {
            return false;
        }
        left = left.trim();
        one = one == null ? "" : one.trim();
        two = two == null ? "" : two.trim();
        BigDecimal ln = toNumber(left);
        BigDecimal on = toNumber(one);
        switch (operator) {
            case "EQ":
                return ln != null && on != null ? ln.compareTo(on) == 0 : left.equals(one);
            case "NEQ":
                return ln != null && on != null ? ln.compareTo(on) != 0 : !left.equals(one);
            case "BETWEEN":
                BigDecimal tn = toNumber(two);
                if (ln != null && on != null && tn != null) {
                    return ln.compareTo(on) >= 0 && ln.compareTo(tn) <= 0;
                }
                return !one.isEmpty() && !two.isEmpty()
                        && left.compareTo(one) >= 0 && left.compareTo(two) <= 0;
            case "GT":
            case "GTE":
            case "LT":
            case "LTE":
                int cmp = ln != null && on != null ? ln.compareTo(on) : left.compareTo(one);
                switch (operator) {
                    case "GT": return cmp > 0;
                    case "GTE": return cmp >= 0;
                    case "LT": return cmp < 0;
                    default: return cmp <= 0;
                }
            default:
                return false;
        }
    }

    /** 数字解析（非数字返回 null，走字符串比较） */
    private static BigDecimal toNumber(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 读表单字段值，带本次求值内缓存（按实例缓存，一次求值只查一次库）。
     *
     * <p>20261122-chenweihua：数据源修正。原实现读 fe_wf_inst_step.form_data ——
     * 该列在库里并不存在（历史遗留 mapper SQL 引用了不存在的列），查询恒抛异常被吞掉，
     * 左值恒为空 → 条件恒不满足，自动化路由形同虚设。表单值的真实暂存落点是
     * fe_wf_instance_draft（详情页提交前调 /workflow/formdata/save，
     * FormDataSaveService.saveDraftRow 按 formKey 每表单写一行，business_key=instId，
     * form_data 为扁平 {fieldId:value}）。字段ID是表单设计内唯一ID，故合并实例全部
     * 表单行后直接按 fieldId 匹配（草稿表无步骤维度，stepId 仅做非空校验）。
     */
    private String fieldValue(String instId, String stepId, String fieldId, Map<String, JsonNode> cache) {
        if (stepId == null || stepId.isBlank() || fieldId == null || fieldId.isBlank()) {
            return null;
        }
        JsonNode merged = cache.computeIfAbsent(instId, iid -> {
            try {
                // 表单模块用原生 JDBC 写草稿表（tenant_id 落列默认值 '0'），与登录租户不一致，
                // 读取须跳过租户过滤才能与写入侧对齐（与 saveDraftRow 同口径）
                List<ProcessInstanceDraftPO> rows = TenantHelper.ignore(() ->
                        processInstanceDraftMapper.selectList(
                                new QueryWrapper<ProcessInstanceDraftPO>().eq("business_key", iid)));
                ObjectNode mergedNode = objectMapper.createObjectNode();
                if (rows != null) {
                    for (ProcessInstanceDraftPO row : rows) {
                        if (row.getFormData() == null || row.getFormData().isBlank()) {
                            continue;
                        }
                        JsonNode node = objectMapper.readTree(row.getFormData());
                        if (node.isObject()) {
                            mergedNode.setAll((ObjectNode) node);
                        }
                    }
                }
                return mergedNode;
            } catch (Exception e) {
                log.warn("[自动化条件] 读取表单暂存数据失败: instId={}, err={}", iid, e.getMessage());
                return objectMapper.nullNode();
            }
        });
        JsonNode v = merged.path(fieldId);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }

    /**
     * 执行 noticeUser 通知（completeTask 引擎推进后调用）。
     * 逐人发送且吞异常，不影响提交主链路。
     */
    public void sendNotice(RouteDecision decision, String instId) {
        if (decision == null || decision.noticeUserIds == null || decision.noticeUserIds.isBlank()
                || instId == null) {
            return;
        }
        InstInfoPO inst = instInfoMapper.selectByInstId(instId);
        String title = inst != null && inst.getTitle() != null && !inst.getTitle().isBlank()
                ? inst.getTitle() : instId;
        String content = "流程「" + title + "」触发自动化通知，请关注。";
        for (String userId : decision.noticeUserIds.split(",")) {
            if (userId.isBlank()) {
                continue;
            }
            try {
                notificationApplicationService.sendNotification(userId.trim(), "流程自动化通知", content, "automation");
            } catch (Exception e) {
                log.warn("[自动化条件] 通知发送失败: instId={}, userId={}, err={}", instId, userId, e.getMessage());
            }
        }
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}