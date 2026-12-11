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

    /**
     * 「未配置」的判定。用户 2026-12-11 决议：三类名单都未配 = 公开表单、全员可见。
     *
     * <p>只判 null/空串不够——库里可能是 " " 或 ",," 这类脏值。
     * 若把它们当成「已配置」，公开表单会被误锁成仅管理员可见，
     * 表现为用户打开报表看到「无权查看」，而管理员在后台明明没配任何限制。
     */
    @Test
    void 未配置名单的判定含脏值() {
        assertTrue(FormDataReportApplicationServiceImpl.isBlankList(null));
        assertTrue(FormDataReportApplicationServiceImpl.isBlankList(""));
        assertTrue(FormDataReportApplicationServiceImpl.isBlankList("   "));
        assertTrue(FormDataReportApplicationServiceImpl.isBlankList(","));
        assertTrue(FormDataReportApplicationServiceImpl.isBlankList(" , , "));
    }

    @Test
    void 有任一非空条目即视为已配置() {
        assertFalse(FormDataReportApplicationServiceImpl.isBlankList("3"));
        assertFalse(FormDataReportApplicationServiceImpl.isBlankList(" , 3 , "));
        assertFalse(FormDataReportApplicationServiceImpl.isBlankList("112,3"));
    }

    /** 已配置时必须整词命中，脏值不能让它退化成「谁都匹配」。 */
    @Test
    void 已配置名单不因脏值放宽匹配() {
        assertTrue(FormDataReportApplicationServiceImpl.containsToken(" , 3 , ", "3"));
        assertFalse(FormDataReportApplicationServiceImpl.containsToken(" , 3 , ", "12"));
        assertFalse(FormDataReportApplicationServiceImpl.containsToken(",,", "3"));
    }
}