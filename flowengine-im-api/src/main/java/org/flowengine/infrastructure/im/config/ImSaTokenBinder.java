package org.flowengine.infrastructure.im.config;

import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.stp.StpUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Supplier;

/**
 * 20260911-新增：在无 HTTP 请求上下文的通道（WebSocket / WebTransport）中临时绑定 Sa-Token，
 * 使 {@link org.flowengine.common.satoken.utils.LoginHelper} / {@link ImSecurityUtil} 能解析当前用户。
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ImSaTokenBinder {

    /**
     * 用 Sa-Token 校验 token，返回绑定的业务 userId。
     *
     * @param token         访问令牌（必填）
     * @param claimedUserId 客户端声称的 userId（可选；若提供必须与 token 一致）
     * @return 校验通过的 userId；失败返回 null
     */
    public static String authenticate(String token, String claimedUserId) {
        if (token == null || token.isBlank()) {
            log.warn("[IM-Auth] 缺少 token");
            return null;
        }
        try {
            Object loginId = StpUtil.getLoginIdByToken(token);
            if (loginId == null) {
                log.warn("[IM-Auth] token 无效或已过期");
                return null;
            }
            String userId = extractUserId(String.valueOf(loginId));
            if (userId == null || userId.isBlank()) {
                return null;
            }
            if (claimedUserId != null && !claimedUserId.isBlank() && !claimedUserId.equals(userId)) {
                log.warn("[IM-Auth] claimedUserId 与 token 不一致: claimed={}, tokenUser={}", claimedUserId, userId);
                return null;
            }
            return userId;
        } catch (Exception e) {
            log.warn("[IM-Auth] 鉴权失败: {}", e.getMessage());
            return null;
        }
    }

    public static void runWithToken(String token, Runnable action) {
        if (action == null) {
            return;
        }
        if (token == null || token.isBlank()) {
            action.run();
            return;
        }
        SaTokenContextMockUtil.setMockContext(() -> {
            StpUtil.setTokenValueToStorage(token);
            action.run();
        });
    }

    public static <T> T callWithToken(String token, Supplier<T> action) {
        if (action == null) {
            return null;
        }
        if (token == null || token.isBlank()) {
            return action.get();
        }
        return SaTokenContextMockUtil.setMockContext(() -> {
            StpUtil.setTokenValueToStorage(token);
            return action.get();
        });
    }

    /** loginId 形如 userType:userId 或纯 userId */
    private static String extractUserId(String loginId) {
        if (loginId == null || loginId.isBlank()) return null;
        int idx = loginId.lastIndexOf(':');
        if (idx >= 0 && idx < loginId.length() - 1) {
            return loginId.substring(idx + 1).trim();
        }
        return loginId.trim();
    }
}
