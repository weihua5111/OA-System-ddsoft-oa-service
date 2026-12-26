package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.ExternalAccessStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 外审授权规则（R-EXT-001）：最小权限 + 有效期；授权状态有效且未到期方可访问；请求资源范围必须落在授权范围内。
 */
public final class ExternalAccessRule {

    private ExternalAccessRule() {
    }

    /** 授权是否当前有效：状态 ACTIVE 且有效期晚于当前时刻。 */
    public static boolean isActive(String status, LocalDateTime expiresAt, LocalDateTime now) {
        LocalDateTime reference = now == null ? LocalDateTime.now() : now;
        return ExternalAccessStatus.ACTIVE.getCode().equals(status)
                && expiresAt != null
                && reference.isBefore(expiresAt);
    }

    /** 请求资源范围是否落在授权范围内（授权列表为空视为未授权）。 */
    public static boolean scopeAllowed(List<String> grantedScopes, String requestedScope) {
        if (grantedScopes == null || grantedScopes.isEmpty()) {
            return false;
        }
        if (requestedScope == null || requestedScope.isBlank()) {
            return false;
        }
        return grantedScopes.contains(requestedScope.trim());
    }
}
