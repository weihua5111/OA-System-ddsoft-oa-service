package org.flowengine.web.service;

import org.flowengine.app.web.domain.vo.SystemUserConfigVo;
import org.flowengine.app.web.service.SettingsActionPort;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 基础设置页（/svc/basic）个人设置 AI 原生 Action 契约的执行器扩展（BASIC-SETTINGS-01）：
 * 只做参数归一化与本人边界防御，并委派确定性领域端口 {@link SettingsActionPort}。
 *
 * <p>权限、Schema、风险、HITL 确认、幂等、审计与事件 Outbox 由 Action Gateway 闸门统一承担；
 * 领域侧（{@link SettingsActionService}）再次校验登录/租户/仅本人并同事务写 ai_outbox_event。
 * 本类不写 SQL、不改业务表、不吞异常、不伪造成功。
 */
@Component
public class SettingsActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "settings.config.list", "settings.config.get", "settings.config.save");

    private final ObjectProvider<SettingsActionPort> port;

    public SettingsActionExtension(ObjectProvider<SettingsActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        rejectCrossUser(a, userId);
        SettingsActionPort p = require(actionCode);
        return switch (actionCode) {
            case "settings.config.list" -> listResult(p.listCurrentUserConfigs());
            case "settings.config.get" -> getResult(p.getCurrentUserConfig(requireText(a, "configType")));
            case "settings.config.save" -> saveResult(p.saveCurrentUserConfig(
                    requireText(a, "configType"), requireContent(a), optText(a, "requestKey")));
            default -> throw new IllegalArgumentException("[SETTINGS_UNSUPPORTED_ACTION] 未支持的个人设置 action: " + actionCode);
        };
    }

    private SettingsActionPort require(String actionCode) {
        SettingsActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[SETTINGS_PORT_UNAVAILABLE] 领域端口未装配: SettingsActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[SETTINGS_UNSUPPORTED_ACTION] 未支持的个人设置 action: " + actionCode);
        }
        return target;
    }

    /** 个人设置只允许操作当前登录用户自己的配置：拒绝身份不一致或显式传入他人 userId 的请求。 */
    private static void rejectCrossUser(Map<String, Object> a, Long gatewayUserId) {
        Long loginId;
        try {
            loginId = LoginHelper.getUserId();
        } catch (Exception e) {
            loginId = null;
        }
        if (loginId == null) {
            throw new ServiceException("[SETTINGS_UNAUTHENTICATED] 未登录用户不能访问个人设置");
        }
        if (gatewayUserId != null && !gatewayUserId.equals(loginId)) {
            throw new ServiceException("[SETTINGS_CROSS_USER_FORBIDDEN] 仅允许访问当前登录用户自己的配置");
        }
        for (String key : new String[]{"userId", "targetUserId", "ownerId"}) {
            Object v = a.get(key);
            if (v != null && !String.valueOf(v).trim().equals(String.valueOf(loginId))) {
                throw new ServiceException("[SETTINGS_CROSS_USER_FORBIDDEN] 仅允许访问当前登录用户自己的配置，禁止指定 " + key);
            }
        }
    }

    private static String requireText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            throw new ServiceException("[SETTINGS_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return String.valueOf(v).trim();
    }

    private static String requireContent(Map<String, Object> a) {
        Object v = a.get("configContent");
        if (v == null) {
            throw new ServiceException("[SETTINGS_CONFIG_CONTENT_REQUIRED] 缺少必填参数: configContent");
        }
        if (!(v instanceof String s)) {
            throw new ServiceException("[SETTINGS_PARAM_INVALID] configContent 必须为 JSON 字符串");
        }
        return s;
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static Map<String, Object> listResult(List<SystemUserConfigVo> rows) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (SystemUserConfigVo row : rows == null ? List.<SystemUserConfigVo>of() : rows) {
            items.add(voMap(row));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("count", items.size());
        out.put("sourceRefs", List.of(sourceRef("settings.config.list")));
        return out;
    }

    private static Map<String, Object> getResult(SystemUserConfigVo vo) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", vo == null ? new LinkedHashMap<String, Object>() : voMap(vo));
        out.put("dataReady", vo != null);
        if (vo == null) {
            out.put("notice", "该类型暂无已保存配置，将使用默认配置");
        }
        out.put("sourceRefs", List.of(sourceRef("settings.config.get")));
        return out;
    }

    private static Map<String, Object> saveResult(SystemUserConfigVo vo) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("saved", true);
        out.put("id", vo.getId());
        out.put("configType", vo.getConfigType());
        out.put("item", voMap(vo));
        return out;
    }

    private static Map<String, Object> voMap(SystemUserConfigVo vo) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", vo.getId());
        m.put("userId", vo.getUserId());
        m.put("configType", vo.getConfigType());
        m.put("configContent", vo.getConfigContent());
        m.put("createTime", vo.getCreateTime());
        m.put("updateTime", vo.getUpdateTime());
        return m;
    }

    private static Map<String, Object> sourceRef(String action) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("objectType", "UserConfig");
        ref.put("table", "system_user_config");
        ref.put("action", action);
        return ref;
    }
}
