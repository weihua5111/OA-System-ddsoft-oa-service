package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.ai.session.StudioAiSessionApplicationService;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-10：Studio AI 多轮编辑会话 Action 执行扩展。
 * <p>
 * 独立 Bean 实现 {@link ActionExecutorExtension}（不修改 OaActionGatewayImpl）：
 * 权限、Schema、风险、HITL（reset 为 L2 需确认）、幂等、审计与事件 Outbox 由 Action Gateway 闸门统一承担，
 * 本类仅解析入参并委派带显式身份的会话应用服务（非管理员仅本人会话，越权明确失败）。
 */
@Component
@RequiredArgsConstructor
public class StudioAiSessionActionExtension implements ActionExecutorExtension {

    public static final String ACTION_LIST = "studio.ai.session.list";
    public static final String ACTION_DETAIL = "studio.ai.session.detail";
    public static final String ACTION_RESET = "studio.ai.session.reset";

    private final StudioAiSessionApplicationService studioAiSessionApplicationService;

    @Override
    public boolean supports(String actionCode) {
        return ACTION_LIST.equals(actionCode)
                || ACTION_DETAIL.equals(actionCode)
                || ACTION_RESET.equals(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> safeArgs = args == null ? Map.of() : args;
        boolean admin = isAdminQuietly();
        switch (actionCode) {
            case ACTION_LIST -> {
                Long projectId = optionalLong(safeArgs.get("projectId"), "projectId");
                Long pageId = optionalLong(safeArgs.get("pageId"), "pageId");
                Object statusRaw = safeArgs.get("status");
                String status = statusRaw == null || String.valueOf(statusRaw).isBlank()
                        ? null : String.valueOf(statusRaw).trim().toUpperCase(java.util.Locale.ROOT);
                int limit = optionalInt(safeArgs.get("limit"), 20);
                List<StudioAiSession> sessions = studioAiSessionApplicationService.listOwned(
                        tenantId, userId, admin, projectId, pageId, status, limit);
                List<Map<String, Object>> items = new ArrayList<>(sessions.size());
                for (StudioAiSession session : sessions) {
                    items.add(StudioAiSessionApplicationService.toView(session));
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("items", items);
                return out;
            }
            case ACTION_DETAIL -> {
                String sessionId = requireText(safeArgs.get("sessionId"), "sessionId");
                StudioAiSession session = studioAiSessionApplicationService.getOwned(
                        tenantId, userId, admin, sessionId);
                return StudioAiSessionApplicationService.toView(session);
            }
            case ACTION_RESET -> {
                String sessionId = requireText(safeArgs.get("sessionId"), "sessionId");
                StudioAiSession session = studioAiSessionApplicationService.resetOwned(
                        tenantId, userId, admin, sessionId);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("sessionId", session.getSessionId());
                out.put("reset", true);
                out.put("status", session.getStatus());
                out.put("session", StudioAiSessionApplicationService.toView(session));
                return out;
            }
            default -> throw new ServiceException("不支持的会话 Action: " + actionCode);
        }
    }

    private static Long optionalLong(Object raw, String field) {
        if (raw == null) {
            return null;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            throw new ServiceException(field + " 格式不正确");
        }
    }

    private static int optionalInt(Object raw, int fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            return number.intValue();
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new ServiceException("limit 格式不正确");
        }
    }

    private static String requireText(Object raw, String field) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            throw new ServiceException(field + " 不能为空");
        }
        return String.valueOf(raw).trim();
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}
