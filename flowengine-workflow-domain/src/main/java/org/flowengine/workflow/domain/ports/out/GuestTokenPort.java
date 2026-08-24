package org.flowengine.workflow.domain.ports.out;

import java.time.LocalDateTime;

/**
 * 访客认证端口
 * 
 * <p>将 GuestTokenService 的职责抽象为 Domain 接口，
 * 允许外部系统（第三方表单、API 集成）通过访客 Token 访问 Workflow。
 */
public interface GuestTokenPort {

    record GuestTokenInfo(
        String token,
        String guestId,
        String source,
        LocalDateTime createTime,
        LocalDateTime expireTime
    ) {}

    /** 生成访客 Token */
    GuestTokenInfo generateToken(String source, Long expireMinutes);

    /** 验证 Token 有效性 */
    boolean validateToken(String token);

    /** 获取访客信息 */
    GuestTokenInfo getGuestInfo(String token);

    /** 刷新 Token */
    boolean refreshToken(String token, Long expireMinutes);

    /** 注销 Token */
    boolean logout(String token);
}
