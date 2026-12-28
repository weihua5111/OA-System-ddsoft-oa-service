package org.flowengine.web.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 菜单管理 AI 原生 Action 契约执行器扩展（MENU-ADMIN / MENU-ADMIN-01）。
 *
 * <p>只做参数归一化并委派确定性领域端口
 * {@link org.flowengine.system.service.MenuAdminActionPort}；权限、Schema、风险、HITL、幂等、
 * 审计与事件 Outbox 由 Action Gateway 闸门统一承担，本类不写 SQL、不直写业务表、不吞异常。</p>
 */
@Component
public class MenuAdminActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "menu.type.list", "menu.node.list",
            "menu.type.save", "menu.type.delete", "menu.type.set-default", "menu.type.copy",
            "menu.node.save", "menu.node.delete", "menu.node.sort");

    private final ObjectProvider<org.flowengine.system.service.MenuAdminActionPort> port;

    public MenuAdminActionExtension(
            ObjectProvider<org.flowengine.system.service.MenuAdminActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        org.flowengine.system.service.MenuAdminActionPort p = require(actionCode);
        return switch (actionCode) {
            case "menu.type.list" -> {
                Long typeId = optLong(a, "typeId", "id");
                boolean enabledOnly = !Boolean.FALSE.equals(optBool(a, "enabledOnly"));
                Map<String, Object> out = new LinkedHashMap<>();
                var types = p.listMenuTypes(typeId, enabledOnly);
                out.put("types", types);
                out.put("count", types == null ? 0 : types.size());
                yield out;
            }
            case "menu.node.list" -> p.queryMenuNodes(optText(a, "type"), optText(a, "parentId"),
                    a.get("isShow") == null ? null : String.valueOf(a.get("isShow")));
            case "menu.type.save" -> p.saveMenuType(new LinkedHashMap<>(a));
            case "menu.type.delete" -> p.deleteMenuType(requireLong(actionCode, a, "typeId", "id"));
            case "menu.type.set-default" -> p.setDefaultMenuType(requireLong(actionCode, a, "typeId", "id"));
            case "menu.type.copy" -> p.copyMenuType(
                    requireLong(actionCode, a, "typeId", "id"),
                    requireText(actionCode, a, "newName", "name"));
            case "menu.node.save" -> p.saveMenuNode(new LinkedHashMap<>(a));
            case "menu.node.delete" -> p.deleteMenuNode(requireLong(actionCode, a, "menuId", "id"), false);
            case "menu.node.sort" -> p.sortMenuNode(
                    requireLong(actionCode, a, "menuId", "id"),
                    requireInt(actionCode, a, "sort", "sortOrder"));
            default -> throw new IllegalArgumentException("[MENU_UNSUPPORTED_ACTION] 未支持的菜单管理 action: " + actionCode);
        };
    }

    private org.flowengine.system.service.MenuAdminActionPort require(String actionCode) {
        org.flowengine.system.service.MenuAdminActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[MENU_PORT_UNAVAILABLE] 领域端口未装配: MenuAdminActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[MENU_UNSUPPORTED_ACTION] 未支持的菜单管理 action: " + actionCode);
        }
        return target;
    }

    private static boolean isMissing(Object v) {
        return v == null || (v instanceof String s && s.isBlank());
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static Boolean optBool(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(v).trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
            return true;
        }
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
            return false;
        }
        throw new IllegalArgumentException("[MENU_PARAM_INVALID] 字段必须为布尔值: " + key);
    }

    private static Long optLong(Map<String, Object> a, String key, String alias) {
        Object v = a.get(key);
        if (isMissing(v)) {
            v = a.get(alias);
        }
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[MENU_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Long requireLong(String actionCode, Map<String, Object> a, String key, String alias) {
        Long v = optLong(a, key, alias);
        if (v == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return v;
    }

    private static Integer requireInt(String actionCode, Map<String, Object> a, String key, String alias) {
        Object v = a.get(key);
        if (isMissing(v)) {
            v = a.get(alias);
        }
        if (isMissing(v)) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static String requireText(String actionCode, Map<String, Object> a, String key, String alias) {
        String v = optText(a, key);
        if (v == null) {
            v = optText(a, alias);
        }
        if (v == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return v;
    }
}
