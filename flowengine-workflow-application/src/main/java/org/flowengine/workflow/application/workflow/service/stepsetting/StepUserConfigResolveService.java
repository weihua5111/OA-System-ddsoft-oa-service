package org.flowengine.workflow.application.workflow.service.stepsetting;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.user.StepSignUserRow;
import org.flowengine.workflow.domain.model.user.StepUserType;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.StepSignUserQueryRepository;
import org.flowengine.workflow.domain.service.ConditionValueFacade;
import org.flowengine.workflow.domain.service.FormDataFacade;
import org.flowengine.workflow.application.workflow.service.UserResolveAppService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 步骤【用户设置】预选人员统一解析入口。
 * 依赖：UserResolveAppService（类型路由）、FormDataFacade（表单取值）、
 *       StepSignUserQueryRepository/InstCcRepository（步骤审批人/抄送人）、ConditionValueFacade（SQL/接口取数）。
 * 被依赖：TaskNextStepService（候选预览）、SubmitPostProcessService（提交兜底+抄送）、StepApproverResolver。
 * 约束：此前各调用点只把 user 型 id 数组塞进 ctx，其余类型的配置值（指定步骤 key、角色/职位 id、
 *       部门、表单字段、条件列表）全部丢弃，导致 19 种预选类型里大半恒空。本服务按类型从配置项
 *       构建完整 ctx 再路由，三处调用点共用同一口径，避免逻辑漂移。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepUserConfigResolveService {

    private final UserResolveAppService userResolveAppService;
    private final FormDataFacade formDataFacade;
    private final StepSignUserQueryRepository stepSignUserQueryRepository;
    private final InstCcRepository instCcRepository;
    private final ConditionValueFacade conditionValueFacade;

    /**
     * 解析一类人员配置列表（sponsorList/participantList/copyList），逐条 resolveItem 后去重合并。
     */
    public List<String> resolveList(Object listObj, String groupKey, String valueKey, UserResolveContext base) {
        if (!(listObj instanceof List<?> list) || list.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> out = new LinkedHashSet<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> entry = (Map<String, Object>) m;
                out.addAll(resolveItem(entry, groupKey, valueKey, base));
            }
        }
        return new ArrayList<>(out);
    }

    /**
     * 解析单条人员配置：按类型把配置值注入 ctx，再交 UserResolveAppService 路由。
     * groupKey/valueKey 因主办/经办/抄送三套字段名不同而参数化。
     */
    public List<String> resolveItem(Map<String, Object> item, String groupKey, String valueKey, UserResolveContext base) {
        String typeCode = str(item.get(groupKey));
        StepUserType type = StepUserType.fromCode(typeCode);
        if (type == null || base == null) {
            return Collections.emptyList();
        }
        Object values = item.get(valueKey);
        try {
            return switch (type.kind()) {
                case USER_IDS -> resolve(type, copy(base).userIds(extractIds(values)).build());
                case DEPT_LEADER, DEPT_LEADER_PARENT, DEPT_DEPUTY, DEPT_CLERK, DEPT_IDS ->
                        resolve(type, copy(base).deptIds(resolveDeptIds(item, values, base)).build());
                case ROLE_IDS -> resolve(type, copy(base).roleIds(stringValues(values)).build());
                case POSITION_IDS -> resolve(type, copy(base).positionIds(stringValues(values)).build());
                case STEP_SPONSOR, STEP_PARTICIPANT, CC_USER, STEP_SPONSOR_SUPERIOR, CC_USER_SUPERIOR ->
                        resolveByConfiguredSteps(type, values, base);
                case STEP_FORM_USER -> resolveStepFormUser(item, base);
                case CONDITION_USER -> evaluateConditionUser(item, base);
                // 发起人/发起人上级/发起人部门系：只依赖 base 上下文，无需配置值
                default -> resolve(type, copy(base).build());
            };
        } catch (Exception e) {
            // 单条配置解析失败降级为空，不打断其它配置项与提交流程
            log.warn("[StepUserConfigResolve] 解析失败: type={}, err={}", typeCode, e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<String> resolve(StepUserType type, UserResolveContext ctx) {
        List<String> ids = userResolveAppService.resolve(type, ctx);
        return ids == null ? Collections.emptyList() : ids;
    }

    /** 指定步骤系：配置值是步骤 key 数组，逐个步骤解析后合并（此前误用当前步骤顶替） */
    private List<String> resolveByConfiguredSteps(StepUserType type, Object values, UserResolveContext base) {
        List<String> keys = stringValues(values);
        if (keys.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> out = new LinkedHashSet<>();
        for (String key : keys) {
            out.addAll(resolve(type, copy(base).stepId(key).build()));
        }
        return new ArrayList<>(out);
    }

    /** 指定表单字段：读配置步骤的表单字段值，交领域层按 id/用户名/部门 自动识别 */
    private List<String> resolveStepFormUser(Map<String, Object> item, UserResolveContext base) {
        String stepId = str(item.get("stepId"));
        String fieldId = str(item.get("formFieldId"));
        if (stepId.isEmpty() || fieldId.isEmpty() || base.getInstId() == null) {
            return Collections.emptyList();
        }
        Object value = formDataFacade.getFieldValue(base.getInstId(), stepId, fieldId);
        if (value == null) {
            return Collections.emptyList();
        }
        Map<String, Object> formData = new HashMap<>();
        formData.put(fieldId, value);
        return resolve(StepUserType.STEP_FORM_USER, copy(base).stepId(stepId).fieldId(fieldId).formData(formData).build());
    }

    /** 部门系：deptType=2 从表单字段取部门 id，否则取配置的部门数组 */
    private List<String> resolveDeptIds(Map<String, Object> item, Object values, UserResolveContext base) {
        if ("2".equals(str(item.get("deptType")))) {
            String stepId = str(item.get("stepId"));
            String fieldId = str(item.get("formFieldId"));
            if (!stepId.isEmpty() && !fieldId.isEmpty() && base.getInstId() != null) {
                Object v = formDataFacade.getFieldValue(base.getInstId(), stepId, fieldId);
                if (v != null) {
                    // 表单部门控件可能存 {id,title} 对象、对象数组或逗号分隔串
                    return extractIds(v instanceof List<?> ? v : List.of(v));
                }
            }
            return Collections.emptyList();
        }
        return extractIds(values);
    }

    // ============================================================
    // 条件用户：按前端 conditionUserList 逐条求值，result(1真2假) 命中即采纳外层 userType/userList 人员
    // ============================================================

    private List<String> evaluateConditionUser(Map<String, Object> item, UserResolveContext base) {
        if (!(item.get("conditionUserList") instanceof List<?> conditions) || conditions.isEmpty()) {
            return Collections.emptyList();
        }
        String personnelType = str(item.get("userType"));
        // 人员类型再套条件用户会无限递归，直接拒绝
        if (personnelType.isEmpty() || "conditionUser".equals(personnelType)) {
            return Collections.emptyList();
        }
        Set<String> out = new LinkedHashSet<>();
        for (Object c : conditions) {
            if (!(c instanceof Map<?, ?> cm)) continue;
            @SuppressWarnings("unchecked")
            Map<String, Object> cond = (Map<String, Object>) cm;
            boolean matched = evaluateCondition(cond, base);
            int result = parseInt(cond.get("result"), 1);
            if ((matched && result == 1) || (!matched && result == 2)) {
                Map<String, Object> personnel = new HashMap<>();
                personnel.put("type", personnelType);
                personnel.put("values", personnelValues(item, personnelType));
                // 条件用户的「人员为」把表单部门/表单人员的取值放在
                // userStepId/userFormId/userFormFieldId，主类型解析读的是 stepId/formFieldId。
                // 这里做字段名桥接，否则这两类子类型恒解析为空。
                personnel.put("deptType", item.get("deptType"));
                personnel.put("stepId", item.get("userStepId"));
                personnel.put("formId", item.get("userFormId"));
                personnel.put("formFieldId", item.get("userFormFieldId"));
                out.addAll(resolveItem(personnel, "type", "values", base));
            }
        }
        return new ArrayList<>(out);
    }

    /**
     * 条件用户「人员为」取值口径：
     * - 指定人/部门负责人系：前端把用户/部门对象写进 userList；
     * - 角色/职位/步骤系：前端把 id（单选字符串或多选数组）写进 userName，后端原实现只读 userList 必然为空。
     */
    private static Object personnelValues(Map<String, Object> item, String personnelType) {
        boolean idInUserName = "role".equals(personnelType)
                || "position".equals(personnelType)
                || "stepSponsor".equals(personnelType)
                || "stepParticipant".equals(personnelType)
                || "ccUser".equals(personnelType)
                || "sponsorSuperior".equals(personnelType)
                || "ccSuperior".equals(personnelType);
        Object value = idInUserName ? item.get("userName") : item.get("userList");
        if (value instanceof List<?> list) {
            return list;
        }
        return value == null ? Collections.emptyList() : List.of(value);
    }

    /** 单条条件求值：左值（字段/步骤审批人） 与 右值（固定值/表单字段/SQL/接口/人员/部门/步骤主办/经办）比较 */
    private boolean evaluateCondition(Map<String, Object> cond, UserResolveContext base) {
        String operator = str(cond.get("operator"));
        if (operator.isEmpty()) return false;
        int condType = parseInt(cond.get("type"), 1);
        List<String> leftList = null;
        String leftScalar = null;
        if (condType == 2) {
            leftList = stepApproverIds(base.getInstId(), str(cond.get("stepId")), parseInt(cond.get("approvalType"), 1));
        } else {
            leftScalar = formValue(base.getInstId(), str(cond.get("stepId")), str(cond.get("formFieldId")));
        }
        // IS NULL / IS NOT NULL 只看左值有无，无需右值
        if ("IS NULL".equals(operator)) return leftList != null ? leftList.isEmpty() : isBlank(leftScalar);
        if ("IS NOT NULL".equals(operator)) return leftList != null ? !leftList.isEmpty() : !isBlank(leftScalar);

        String valType = str(cond.get("valType"));
        List<String> rightList = null;
        String rightScalar = null;
        String rightScalarTwo = null;
        switch (valType) {
            case "formComponent" -> rightScalar = formValue(base.getInstId(), str(cond.get("stepIdCompare")), str(cond.get("formFieldIdCompare")));
            case "sql" -> rightScalar = conditionValueFacade.fetchBySql(connMap(cond.get("databaseConnectionConfig")), str(cond.get("sql")));
            case "Interface" -> rightScalar = conditionValueFacade.fetchByInterface(connMap(cond.get("databaseConnectionConfig")), str(cond.get("Interface")));
            case "user" -> rightList = extractIds(cond.get("user"));
            case "dept" -> rightList = extractIds(cond.get("dept"));
            case "sponsor" -> rightList = stepApproverIds(base.getInstId(), str(cond.get("appointStepId")), 1);
            case "partnerUser" -> rightList = stepApproverIds(base.getInstId(), str(cond.get("appointStepId")), 2);
            default -> {
                rightScalar = str(cond.get("fixedVal"));
                rightScalarTwo = str(cond.get("fixedValTwo"));
            }
        }
        // BETWEEN 的右值2 原实现只在固定值分支读取，
        // 表单字段/SQL/接口三种取值方式的区间上界恒为 null，numericCompare 会把上界当 0，条件静默误判。
        if ("BETWEEN".equals(operator) && rightScalarTwo == null) {
            rightScalarTwo = secondRightValue(cond, valType, base);
        }
        if (leftList != null) {
            // 步骤审批人左值：正向运算符任一命中即真；负向(NE/NOT LIKE)需全员满足，空集视为真
            boolean negative = "NE".equals(operator) || "NOT LIKE".equals(operator);
            if (leftList.isEmpty()) return negative;
            for (String l : leftList) {
                boolean hit = compare(l, operator, rightList, rightScalar, rightScalarTwo);
                if (negative && !hit) return false;
                if (!negative && hit) return true;
            }
            return negative;
        }
        return compare(leftScalar, operator, rightList, rightScalar, rightScalarTwo);
    }

    /** BETWEEN 区间上界：按 valType 读取前端对应的“值2”控件字段 */
    private String secondRightValue(Map<String, Object> cond, String valType, UserResolveContext base) {
        return switch (valType) {
            case "formComponent" -> formValue(base.getInstId(),
                    str(cond.get("stepIdCompareTwo")), str(cond.get("formFieldIdCompareTwo")));
            case "sql" -> conditionValueFacade.fetchBySql(
                    connMap(cond.get("databaseConnectionConfigTwo")), str(cond.get("sqlTwo")));
            case "Interface" -> conditionValueFacade.fetchByInterface(
                    connMap(cond.get("databaseConnectionConfigTwo")), str(cond.get("InterfaceTwo")));
            default -> null;
        };
    }

    /** 标量/集合比较：右值为集合时按"任一元素满足"判定（EQ 即包含语义） */
    private boolean compare(String left, String operator, List<String> rightList, String right, String rightTwo) {
        if (rightList != null) {
            if ("NE".equals(operator)) {
                for (String r : rightList) if (cmp(left, "EQ", r, null)) return false;
                return true;
            }
            for (String r : rightList) if (cmp(left, operator, r, rightTwo)) return true;
            return false;
        }
        return cmp(left, operator, right, rightTwo);
    }

    private boolean cmp(String left, String operator, String right, String rightTwo) {
        String l = left == null ? "" : left;
        String r = right == null ? "" : right;
        return switch (operator) {
            case "EQ" -> l.equals(r);
            case "NE" -> !l.equals(r);
            case "LIKE" -> l.contains(r.replace("%", ""));
            case "NOT LIKE" -> !l.contains(r.replace("%", ""));
            case "GT", "GE", "LT", "LE", "BETWEEN" -> numericCompare(l, operator, r, rightTwo);
            default -> false;
        };
    }

    /** 数值优先比较，非数值退化为字典序（与旧系统字符串比较口径一致） */
    private boolean numericCompare(String l, String operator, String r, String rTwo) {
        try {
            double a = Double.parseDouble(l);
            double b = Double.parseDouble(r);
            return switch (operator) {
                case "GT" -> a > b;
                case "GE" -> a >= b;
                case "LT" -> a < b;
                case "LE" -> a <= b;
                case "BETWEEN" -> a >= b && a <= Double.parseDouble(rTwo == null ? "" : rTwo);
                default -> false;
            };
        } catch (NumberFormatException e) {
            int c = l.compareTo(r);
            return switch (operator) {
                case "GT" -> c > 0;
                case "GE" -> c >= 0;
                case "LT" -> c < 0;
                case "LE" -> c <= 0;
                case "BETWEEN" -> c >= 0 && l.compareTo(rTwo == null ? "" : rTwo) <= 0;
                default -> false;
            };
        }
    }

    /** 步骤审批人：userType 1主办 2经办 取已办签字人；3抄送 取 inst_cc */
    private List<String> stepApproverIds(String instId, String stepId, int approvalType) {
        if (instId == null || stepId.isEmpty()) return Collections.emptyList();
        if (approvalType == 3) {
            List<String> ids = new ArrayList<>();
            for (InstCc cc : instCcRepository.findByInstId(instId)) {
                if (stepId.equals(cc.getStepId()) && cc.getCcToUserId() != null) ids.add(cc.getCcToUserId());
            }
            return ids;
        }
        List<String> ids = new ArrayList<>();
        for (StepSignUserRow row : stepSignUserQueryRepository.listByInstIdAndStepId(instId, stepId)) {
            if (row.userType() != null && row.userType() == approvalType
                    && row.dealStatus() != null && row.dealStatus() == 1 && row.userId() != null) {
                ids.add(row.userId());
            }
        }
        return ids;
    }

    private String formValue(String instId, String stepId, String fieldId) {
        if (instId == null || stepId.isEmpty() || fieldId.isEmpty()) return null;
        Object v = formDataFacade.getFieldValue(instId, stepId, fieldId);
        return v == null ? null : String.valueOf(v);
    }

    // ============================================================
    // 工具
    // ============================================================

    private UserResolveContext.UserResolveContextBuilder copy(UserResolveContext base) {
        return UserResolveContext.builder()
                .instId(base.getInstId())
                .procId(base.getProcId())
                .stepId(base.getStepId())
                .currentUserId(base.getCurrentUserId())
                .starterId(base.getStarterId())
                .tenantId(base.getTenantId())
                .variables(base.getVariables());
    }

    /** 配置值数组 → id 列表：兼容 {id}/{userId} 对象、字符串、数字 */
    private static List<String> extractIds(Object values) {
        if (!(values instanceof List<?> arr)) return Collections.emptyList();
        List<String> ids = new ArrayList<>();
        for (Object o : arr) {
            if (o instanceof Map<?, ?> m) {
                Object id = m.get("id") != null ? m.get("id") : m.get("userId");
                if (id != null && !String.valueOf(id).isBlank()) ids.add(String.valueOf(id));
            } else if (o != null && !String.valueOf(o).isBlank()) {
                ids.add(String.valueOf(o));
            }
        }
        return ids;
    }

    /** 配置值数组 → 字符串列表（步骤 key/角色 id/职位 id 均为纯字符串，兼容对象取 id） */
    private static List<String> stringValues(Object values) {
        return extractIds(values);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> connMap(Object conn) {
        return conn instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static int parseInt(Object v, int def) {
        if (v instanceof Number n) return n.intValue();
        try {
            return v == null ? def : Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}