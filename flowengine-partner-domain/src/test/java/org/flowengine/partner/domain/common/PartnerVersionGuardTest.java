package org.flowengine.partner.domain.common;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 乐观锁版本守卫测试。
 *
 * <p>结算与履约应用服务原先各持一份私有 assertVersion，判定与文案逐字同构，
 * 收进本守卫成为单一真源。本测试锁住搬迁后的行为与搬迁前逐字一致——
 * 包括固定冲突文案（契约 A.0，前端原样弹用户，改字等于改对外表现）。
 */
@Tag("dev")
class PartnerVersionGuardTest {

    @Test
    void 版本一致时通过() {
        assertDoesNotThrow(() -> PartnerVersionGuard.assertVersion(1, 1));
        assertDoesNotThrow(() -> PartnerVersionGuard.assertVersion(7, 7));
    }

    @Test
    void 入参版本缺失拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> PartnerVersionGuard.assertVersion(1, null));
        assertEquals("数据已被其他会话修改，请刷新后重试", ex.getMessage());
    }

    @Test
    void 版本不一致拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> PartnerVersionGuard.assertVersion(2, 1));
        assertEquals("数据已被其他会话修改，请刷新后重试", ex.getMessage());
    }

    @Test
    void 当前版本为null而入参非null仍判冲突() {
        // 脏数据（库内 version 为 null）不放行：incoming.equals(null) 恒 false
        ServiceException ex = assertThrows(ServiceException.class,
                () -> PartnerVersionGuard.assertVersion(null, 1));
        assertEquals("数据已被其他会话修改，请刷新后重试", ex.getMessage());
    }

    @Test
    void 两侧均为null按入参缺失拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> PartnerVersionGuard.assertVersion(null, null));
        assertEquals("数据已被其他会话修改，请刷新后重试", ex.getMessage());
    }
}