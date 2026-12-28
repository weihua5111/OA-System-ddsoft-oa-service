package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.api.StudioAiGenerationController;
import org.flowengine.studio.application.ai.generation.StudioAiGenerationApplicationService;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-09 WP2：Studio AI 生成 run 查询/取消 Action 执行扩展。
 * <p>
 * 独立 Bean 实现 {@link ActionExecutorExtension}（不修改 OaActionGatewayImpl）：
 * 权限、Schema、风险、HITL、幂等、审计与事件 Outbox 由 Action Gateway 闸门统一承担，
 * 本类仅解析入参并委派带显式身份的领域查询/取消服务。
 */
@Component
@RequiredArgsConstructor
public class StudioAiGenerationActionExtension implements ActionExecutorExtension {

    public static final String ACTION_LIST = "studio.ai.generation.list";
    public static final String ACTION_DETAIL = "studio.ai.generation.detail";
    public static final String ACTION_CANCEL = "studio.ai.generation.cancel";

    private final StudioAiGenerationApplicationService studioAiGenerationApplicationService;

    @Override
    public boolean supports(String actionCode) {
        return ACTION_LIST.equals(actionCode)
                || ACTION_DETAIL.equals(actionCode)
                || ACTION_CANCEL.equals(actionCode);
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
                        ? null : String.valueOf(statusRaw).trim();
                int limit = optionalInt(safeArgs.get("limit"), 20);
                List<StudioAiGeneration> runs = studioAiGenerationApplicationService.listRunsOwned(
                        tenantId, userId, admin, projectId, pageId, status, limit);
                List<Map<String, Object>> items = new ArrayList<>(runs.size());
                for (StudioAiGeneration run : runs) {
                    items.add(StudioAiGenerationController.toRunView(run));
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("items", items);
                return out;
            }
            case ACTION_DETAIL -> {
                String runId = requireText(safeArgs.get("runId"), "runId");
                StudioAiGeneration run = studioAiGenerationApplicationService.getRunOwned(
                        tenantId, userId, admin, runId);
                return StudioAiGenerationController.toRunView(run);
            }
            case ACTION_CANCEL -> {
                String runId = requireText(safeArgs.get("runId"), "runId");
                boolean cancelled = studioAiGenerationApplicationService.cancelOwned(
                        tenantId, userId, admin, runId);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("runId", runId);
                out.put("cancelled", cancelled);
                return out;
            }
            default -> throw new ServiceException("不支持的生成 Action: " + actionCode);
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
