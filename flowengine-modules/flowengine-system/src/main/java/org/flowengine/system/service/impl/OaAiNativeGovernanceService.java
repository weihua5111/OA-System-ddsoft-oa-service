package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OA 六模块 AI 原生写入分级 / 灰度 / 一键关闭的运行时治理（20261227-chenweihua，v5 9.5 G0～G2）。
 *
 * <p>依赖：OaAiNativeGovernanceProperties（配置默认值）；被依赖：ActionGatewayActionService（执行前门禁）、
 * OaAiNativeGovernanceController（查询与运行时切换）。
 * 约束：
 * <ul>
 *   <li>只在网关层对六模块 Action 生效，不侵入领域服务与经典 REST。</li>
 *   <li>切换立即生效并可记录审计；重启或 reset 后回到配置文件/环境变量默认值（5 分钟内可回退）。</li>
 *   <li>拒绝必须返回明确错误码，不得吞异常或伪装成功。</li>
 * </ul>
 */
@Service
public class OaAiNativeGovernanceService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final int MAX_AUDIT = 50;
    private static final List<String> STAGES = List.of("G0", "G1", "G2");
    private static final Map<String, String> FALLBACK_ROUTES = Map.of(
            "calendar", "/rili-calendar",
            "helpdocs", "/help-docs",
            "filemanager", "/filemanager/filemanager",
            "infoportal", "/info/portal",
            "dataquery", "/data-query/list",
            "okr", "/okr/dashboards");

    private final OaAiNativeGovernanceProperties properties;

    private volatile boolean enabled;
    private volatile String stage;
    private volatile List<String> disabledActions;
    private volatile List<String> grayTenants;
    private volatile List<String> grayDeptIds;
    private volatile List<String> grayRoleKeys;
    private volatile boolean runtimeOverride;
    private volatile String updatedAt;
    private volatile Long updatedBy;
    private final List<Map<String, Object>> auditLog = Collections.synchronizedList(new ArrayList<>());

    public OaAiNativeGovernanceService(OaAiNativeGovernanceProperties properties) {
        this.properties = properties;
        applyConfigDefaults();
    }

    private void applyConfigDefaults() {
        this.enabled = properties.isEnabled();
        this.stage = properties.normalizedStage();
        this.disabledActions = copy(properties.getDisabledActions());
        this.grayTenants = copy(properties.getGrayTenants());
        this.grayDeptIds = copy(properties.getGrayDeptIds());
        this.grayRoleKeys = copy(properties.getGrayRoleKeys());
        this.runtimeOverride = false;
        this.updatedAt = null;
        this.updatedBy = null;
    }

    /**
     * 网关执行前门禁：非六模块 Action 直接放行；八模块内按「关闭 → 动作禁用 → 灰度 → 分级」顺序判定。
     */
    public Decision check(String actionCode, String capabilityType, String risk, boolean dryRun,
                          boolean agent, String tenantId, LoginUser user) {
        if (!OaAiNativeGovernanceProperties.isOaAction(actionCode)) {
            return Decision.allow();
        }
        if (!enabled) {
            return Decision.deny("ACTION_AI_DISABLED",
                    "AI 原生入口已一键关闭，请回到经典页面办理: " + actionCode);
        }
        if (disabledActions.contains(actionCode)) {
            return Decision.deny("ACTION_AI_ACTION_DISABLED",
                    "该能力尚未通过开放门，当前保持关闭态: " + actionCode);
        }
        if (!inGray(tenantId, user)) {
            return Decision.deny("ACTION_AI_GRAY_BLOCKED",
                    "当前租户/部门/角色不在 AI 原生灰度范围: " + actionCode);
        }
        boolean queryOnly = "QUERY".equalsIgnoreCase(capabilityType) || "L0".equals(risk);
        String current = stage;
        if ("G0".equals(current) && !queryOnly) {
            return Decision.deny("ACTION_AI_STAGE_BLOCKED",
                    "AI 原生写能力尚未开放（当前 " + current + " 只读）: " + actionCode);
        }
        if ("G1".equals(current) && !queryOnly && !dryRun) {
            return Decision.deny("ACTION_AI_STAGE_BLOCKED",
                    "AI 原生写能力当前仅支持草稿预演（dryRun），确认型写入需 G2: " + actionCode);
        }
        return Decision.allow();
    }

    /** 灰度判定：三类灰度均为空表示不限制；任一维度命中即纳入灰度。 */
    private boolean inGray(String tenantId, LoginUser user) {
        if (grayTenants.isEmpty() && grayDeptIds.isEmpty() && grayRoleKeys.isEmpty()) {
            return true;
        }
        if (tenantId != null && grayTenants.contains(tenantId)) {
            return true;
        }
        if (user != null && user.getDeptId() != null && grayDeptIds.contains(String.valueOf(user.getDeptId()))) {
            return true;
        }
        if (user != null && user.getRoles() != null) {
            for (RoleDTO role : user.getRoles()) {
                if (role != null && role.getRoleKey() != null && grayRoleKeys.contains(role.getRoleKey())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 当前生效状态快照（供运维查询与 -06 门控证据落盘）。 */
    public Map<String, Object> state() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("enabled", enabled);
        out.put("stage", stage);
        out.put("rollbackSeconds", properties.getRollbackSeconds());
        out.put("disabledActions", new ArrayList<>(disabledActions));
        out.put("allowedActions", allowedActions());
        out.put("dryRunOnlyActions", dryRunOnlyActions());
        out.put("grayTenants", new ArrayList<>(grayTenants));
        out.put("grayDeptIds", new ArrayList<>(grayDeptIds));
        out.put("grayRoleKeys", new ArrayList<>(grayRoleKeys));
        out.put("fallbackClassicRoutes", FALLBACK_ROUTES);
        out.put("carryContextOnHandoff", true);
        out.put("runtimeOverride", runtimeOverride);
        out.put("updatedAt", updatedAt);
        out.put("updatedBy", updatedBy);
        List<Map<String, Object>> audit;
        synchronized (auditLog) {
            audit = new ArrayList<>(auditLog);
        }
        out.put("audit", audit);
        return out;
    }

    /** 当前状态下可完整调用的六模块 Action（一键关闭时为空；读动作 + G2 且未禁用的写动作）。 */
    public List<String> allowedActions() {
        List<String> out = new ArrayList<>();
        if (!enabled) {
            return out;
        }
        out.addAll(OaAiNativeGovernanceProperties.QUERY_ACTIONS);
        if ("G2".equals(stage)) {
            for (String action : OaAiNativeGovernanceProperties.WRITE_ACTIONS) {
                if (!disabledActions.contains(action)) {
                    out.add(action);
                }
            }
        }
        return out;
    }

    /** G1 下仅允许 dryRun 预演的写动作（一键关闭时为空）。 */
    public List<String> dryRunOnlyActions() {
        List<String> out = new ArrayList<>();
        if (!enabled || !"G1".equals(stage)) {
            return out;
        }
        for (String action : OaAiNativeGovernanceProperties.WRITE_ACTIONS) {
            if (!disabledActions.contains(action)) {
                out.add(action);
            }
        }
        return out;
    }

    /**
     * 运行时切换（一键关闭 / 降级 / 灰度调整 / 单动作收回写权限）。
     * 未提供的字段保持当前值；显式 reset=true 时回到配置文件/环境变量默认值。
     */
    public Map<String, Object> update(Map<String, Object> body, Long actorId) {
        Map<String, Object> before = snapshotForAudit();
        boolean reset = Boolean.TRUE.equals(body.get("reset"));
        if (reset) {
            applyConfigDefaults();
        } else {
            if (body.containsKey("enabled")) {
                Object raw = body.get("enabled");
                if (!(raw instanceof Boolean)) {
                    throw new ServiceException("[OA_AI_ENABLED_INVALID] enabled 必须为布尔值");
                }
                enabled = (Boolean) raw;
            }
            if (body.containsKey("stage")) {
                String raw = str(body.get("stage"));
                String normalized = raw == null ? "" : raw.trim().toUpperCase();
                if (!STAGES.contains(normalized)) {
                    throw new ServiceException("[OA_AI_STAGE_INVALID] stage 仅支持 G0 / G1 / G2");
                }
                stage = normalized;
            }
            if (body.containsKey("disabledActions")) {
                List<String> list = stringList(body.get("disabledActions"), "disabledActions");
                for (String action : list) {
                    if (!OaAiNativeGovernanceProperties.isOaAction(action)) {
                        throw new ServiceException("[OA_AI_ACTION_UNKNOWN] 非六模块已登记 Action: " + action);
                    }
                }
                disabledActions = list;
            }
            if (body.containsKey("grayTenants")) {
                grayTenants = stringList(body.get("grayTenants"), "grayTenants");
            }
            if (body.containsKey("grayDeptIds")) {
                grayDeptIds = stringList(body.get("grayDeptIds"), "grayDeptIds");
            }
            if (body.containsKey("grayRoleKeys")) {
                grayRoleKeys = stringList(body.get("grayRoleKeys"), "grayRoleKeys");
            }
            runtimeOverride = true;
        }
        updatedAt = LocalDateTime.now().format(TS);
        updatedBy = actorId;
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("at", updatedAt);
        entry.put("by", actorId);
        entry.put("action", reset ? "reset" : "update");
        entry.put("before", before);
        entry.put("after", snapshotForAudit());
        synchronized (auditLog) {
            if (auditLog.size() >= MAX_AUDIT) {
                auditLog.remove(0);
            }
            auditLog.add(entry);
        }
        return state();
    }

    private Map<String, Object> snapshotForAudit() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("enabled", enabled);
        out.put("stage", stage);
        out.put("disabledActions", new ArrayList<>(disabledActions));
        out.put("grayTenants", new ArrayList<>(grayTenants));
        out.put("grayDeptIds", new ArrayList<>(grayDeptIds));
        out.put("grayRoleKeys", new ArrayList<>(grayRoleKeys));
        return out;
    }

    private static List<String> copy(Collection<String> source) {
        return source == null ? new ArrayList<>() : new ArrayList<>(source);
    }

    private static String str(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }

    private static List<String> stringList(Object raw, String field) {
        if (!(raw instanceof List<?> list)) {
            throw new ServiceException("[OA_AI_PARAM_INVALID] " + field + " 必须为字符串数组");
        }
        List<String> out = new ArrayList<>();
        for (Object item : list) {
            if (item == null) {
                continue;
            }
            String value = String.valueOf(item).trim();
            if (!value.isEmpty()) {
                out.add(value);
            }
        }
        return out;
    }

    /** 治理判定结果：allowed=false 时必须带明确错误码与原因。 */
    public record Decision(boolean allowed, String code, String message) {
        static Decision allow() {
            return new Decision(true, null, null);
        }

        static Decision deny(String code, String message) {
            return new Decision(false, code, message);
        }
    }
}
