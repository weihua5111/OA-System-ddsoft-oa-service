package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.ai.dataproxy.StudioDataSourceProxyApplicationService;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-12 WP2：Studio 受管数据源代理 Action 执行扩展。
 * <p>
 * 独立 Bean 实现 {@link ActionExecutorExtension}（不修改 OaActionGatewayImpl）：
 * 权限、Schema、风险、幂等、审计与事件 Outbox 由 Action Gateway 闸门统一承担，
 * 本类仅解析入参并委派 {@link StudioDataSourceProxyApplicationService}（static/mock 直接返回，
 * action 再经内层 Action 网关执行，受治理写操作的 HITL 由内层 Action 契约与 Policy 强制）。
 */
@Component
@RequiredArgsConstructor
public class StudioDataSourceActionExtension implements ActionExecutorExtension {

    public static final String ACTION_RESOLVE = StudioDataSourceProxyApplicationService.PROXY_ACTION;

    private final StudioDataSourceProxyApplicationService studioDataSourceProxyApplicationService;

    @Override
    public boolean supports(String actionCode) {
        return ACTION_RESOLVE.equals(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        if (!ACTION_RESOLVE.equals(actionCode)) {
            throw new ServiceException("不支持的数据源代理 Action: " + actionCode);
        }
        Map<String, Object> safeArgs = args == null ? Map.of() : args;
        Long pageId = requireLong(safeArgs.get("pageId"), "pageId");
        String dataSourceId = requireText(safeArgs.get("dataSourceId"), "dataSourceId");
        String argsJson = optionalText(safeArgs.get("args"));
        String confirmCode = optionalText(safeArgs.get("confirmCode"));
        String requestKey = optionalText(safeArgs.get("requestKey"));
        return studioDataSourceProxyApplicationService.resolveOwned(tenantId, userId, isAdminQuietly(),
                pageId, dataSourceId, argsJson, confirmCode, requestKey);
    }

    private static Long requireLong(Object raw, String field) {
        Long value = optionalLong(raw);
        if (value == null) {
            throw new ServiceException(field + " 不能为空");
        }
        return value;
    }

    private static Long optionalLong(Object raw) {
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
            throw new ServiceException("pageId 格式不正确");
        }
    }

    private static String requireText(Object raw, String field) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            throw new ServiceException(field + " 不能为空");
        }
        return String.valueOf(raw).trim();
    }

    private static String optionalText(Object raw) {
        if (raw == null) {
            return null;
        }
        String text = String.valueOf(raw).trim();
        return text.isEmpty() ? null : text;
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}
