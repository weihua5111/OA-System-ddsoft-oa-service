package org.flowengine.application.form.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 授权名单匹配测试。
 *
 * <p>盯的是子串误放行：{@code role_list} 存 {@code "112,3"} 时，
 * 若用 {@code String.contains("12")} 判定，角色 12 会被当成有权限，
 * 而这正是本次修 {@code checkDataAuthority} 恒放行时要堵住的那类越权入口。
 */
@Tag("dev")
class FormDataReportAuthorityTest {

    @Test
    void 整词命中才算有权限() {
        assertTrue(FormDataReportApplicationServiceImpl.containsToken("112,3", "3"));
        assertTrue(FormDataReportApplicationServiceImpl.containsToken(" 112 , 3 ", "112"));
        assertTrue(FormDataReportApplicationServiceImpl.containsToken("7", "7"));
    }

    @Test
    void 子串命中不算有权限() {
        assertFalse(FormDataReportApplicationServiceImpl.containsToken("112,3", "12"),
                "子串匹配会把角色 12 误判进 112 的授权名单");
        assertFalse(FormDataReportApplicationServiceImpl.containsToken("112,3", "1"));
        assertFalse(FormDataReportApplicationServiceImpl.containsToken("30", "3"));
    }

    @Test
    void 空名单与空值一律拒绝() {
        assertFalse(FormDataReportApplicationServiceImpl.containsToken(null, "3"));
        assertFalse(FormDataReportApplicationServiceImpl.containsToken("", "3"));
        assertFalse(FormDataReportApplicationServiceImpl.containsToken("  ", "3"));
        assertFalse(FormDataReportApplicationServiceImpl.containsToken("3", null));
    }
}