package org.flowengine.partner.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 伙伴角色项的领域规则测试。
 *
 * <p>角色日期校验（validateDates，原主档应用服务私有 validateRoleDate 的两次调用）
 * 搬进实体后本测试锁住校验顺序、trim 口径、空白跳过与文案与搬迁前逐字一致。
 */
@Tag("dev")
class PartnerRoleItemTest {

    private PartnerRoleItem item(String qualifiedDate, String expireDate) {
        PartnerRoleItem item = new PartnerRoleItem();
        item.setQualifiedDate(qualifiedDate);
        item.setExpireDate(expireDate);
        return item;
    }

    @Test
    void 日期均缺失视为未填跳过() {
        assertDoesNotThrow(() -> item(null, null).validateDates());
    }

    @Test
    void 空白日期视为未填跳过() {
        assertDoesNotThrow(() -> item("", "   ").validateDates());
    }

    @Test
    void 合法日期通过() {
        assertDoesNotThrow(() -> item("2026-01-01", "2026-12-31").validateDates());
    }

    @Test
    void 解析前先trim() {
        assertDoesNotThrow(() -> item(" 2026-01-01 ", " 2026-12-31 ").validateDates());
    }

    @Test
    void 资格日期非法拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> item("2026-13-01", null).validateDates());
        assertEquals("角色资格日期格式不正确，应为 yyyy-MM-dd", ex.getMessage());
    }

    @Test
    void 到期日非法拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> item(null, "2026/12/31").validateDates());
        assertEquals("角色到期日格式不正确，应为 yyyy-MM-dd", ex.getMessage());
    }

    @Test
    void 两个日期均非法先报资格日期文案() {
        // 校验顺序：先资格日期后到期日，与搬迁前 writeRoles 的调用顺序一致
        ServiceException ex = assertThrows(ServiceException.class,
                () -> item("bad", "bad").validateDates());
        assertEquals("角色资格日期格式不正确，应为 yyyy-MM-dd", ex.getMessage());
    }

    @Test
    void 非补零格式拒绝() {
        // yyyy-MM-dd 模式要求月日两位，2026-1-1 解析失败
        ServiceException ex = assertThrows(ServiceException.class,
                () -> item("2026-1-1", null).validateDates());
        assertEquals("角色资格日期格式不正确，应为 yyyy-MM-dd", ex.getMessage());
    }
}