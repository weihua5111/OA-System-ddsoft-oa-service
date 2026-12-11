package org.flowengine.workflow.domain.model.user;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 用户ID纯规则行为锁定测试。
 *
 * <p>20261212-chenweihua：规则原在 TaskSupportService.normalizeUserId 与
 * 各入口各自手写的「登录态优先、传入值兜底」分支里。本测试锁住搬迁前的
 * 归一化口径（最后一个冒号、末尾冒号不截取、空白原样返回）与兜底取向，
 * 任何入口改判定都过同一套断言。
 */
@Tag("dev")
class UserIdsTest {

    // ---------- normalize ----------

    @Test
    void 空值与空白原样返回不做归一化() {
        assertNull(UserIds.normalize(null));
        assertEquals("", UserIds.normalize(""));
        assertEquals("   ", UserIds.normalize("   "));
    }

    @Test
    void 租户前缀取最后一个冒号之后的部分() {
        assertEquals("456", UserIds.normalize("123:456"));
        assertEquals("c", UserIds.normalize("a:b:c"));
        assertEquals("456", UserIds.normalize(":456"));
    }

    @Test
    void 无冒号时仅去首尾空白() {
        assertEquals("456", UserIds.normalize("456"));
        assertEquals("456", UserIds.normalize("  456  "));
    }

    @Test
    void 冒号在末尾时不截取保持原值() {
        assertEquals("123:", UserIds.normalize("123:"));
        assertEquals("123:", UserIds.normalize(" 123: "));
    }

    // ---------- firstPresent ----------

    @Test
    void 登录态非空时优先取登录态() {
        assertEquals("100", UserIds.firstPresent("100", "200"));
    }

    @Test
    void 登录态为空或空白时兜底取传入值() {
        assertEquals("200", UserIds.firstPresent(null, "200"));
        assertEquals("200", UserIds.firstPresent("", "200"));
        assertEquals("200", UserIds.firstPresent("   ", "200"));
    }

    @Test
    void 两者都取不到时返回null由调用方拒绝() {
        assertNull(UserIds.firstPresent(null, null));
        assertNull(UserIds.firstPresent("", "   "));
        assertNull(UserIds.firstPresent("  ", null));
    }
}