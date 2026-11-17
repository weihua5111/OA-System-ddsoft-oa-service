package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：授权域纯计算测试（真源 demo/authorization.ts）。
 * 钉住 authIssuesOf 5 判定独立 if 累积、checkOrder 匹配与 fallback、
 * issues 顺序（越区→越线→暂停→终止→过期/未生效→额度）、
 * 额度仅 active&&inPeriod&&mode!=settled 才查、new 占用+本单 / open 只查占用、
 * sumOpenAmount null 金额按 0、num 去尾零。
 */
@Tag("dev")
@Tag("local")
class AuthorizationCalcTest {

    private static final String TODAY = "2026-11-16";

    // ==================== authIssuesOf ====================

    @Test
    void 健康结论_健康授权无异常() {
        FePartnerAuthorization a = auth(1L, "active", "2026-01-01", "2026-12-31", "100");
        List<String> issues = AuthorizationCalc.authIssuesOf(a, List.of("华东"), List.of("整机"), TODAY);
        assertTrue(issues.isEmpty());
    }

    @Test
    void 健康结论_过期仍生效() {
        FePartnerAuthorization a = auth(1L, "active", "2026-01-01", "2026-11-15", "100");
        List<String> issues = AuthorizationCalc.authIssuesOf(a, List.of("华东"), List.of("整机"), TODAY);
        assertEquals(List.of("已过有效期仍标「生效中」"), issues);
    }

    @Test
    void 健康结论_零额度与负额度与null额度() {
        FePartnerAuthorization zero = auth(1L, "active", "2026-01-01", "2026-12-31", "0");
        assertEquals(List.of("授信额度为零或负值"),
                AuthorizationCalc.authIssuesOf(zero, List.of("华东"), List.of("整机"), TODAY));
        FePartnerAuthorization neg = auth(1L, "active", "2026-01-01", "2026-12-31", "-5");
        assertEquals(List.of("授信额度为零或负值"),
                AuthorizationCalc.authIssuesOf(neg, List.of("华东"), List.of("整机"), TODAY));
        FePartnerAuthorization nullLimit = auth(1L, "active", "2026-01-01", "2026-12-31", "100");
        nullLimit.setCreditLimit(null);
        assertEquals(List.of("授信额度为零或负值"),
                AuthorizationCalc.authIssuesOf(nullLimit, List.of("华东"), List.of("整机"), TODAY));
    }

    @Test
    void 健康结论_缺区域缺产品线_独立累积() {
        FePartnerAuthorization a = auth(1L, "active", "2026-01-01", "2026-12-31", "100");
        assertEquals(List.of("授权区域缺失", "授权产品线缺失"),
                AuthorizationCalc.authIssuesOf(a, List.of(), List.of(), TODAY));
        assertEquals(List.of("授权区域缺失"),
                AuthorizationCalc.authIssuesOf(a, null, List.of("整机"), TODAY));
    }

    @Test
    void 健康结论_暂停缺原因() {
        FePartnerAuthorization a = auth(1L, "suspended", "2026-01-01", "2026-12-31", "100");
        assertEquals(List.of("暂停缺少原因"),
                AuthorizationCalc.authIssuesOf(a, List.of("华东"), List.of("整机"), TODAY));
        a.setSuspendReason("渠道整顿");
        assertTrue(AuthorizationCalc.authIssuesOf(a, List.of("华东"), List.of("整机"), TODAY).isEmpty());
    }

    @Test
    void 健康结论_多异常按demo顺序累积() {
        FePartnerAuthorization a = auth(1L, "active", "2026-01-01", "2026-11-15", "0");
        List<String> issues = AuthorizationCalc.authIssuesOf(a, List.of(), List.of(), TODAY);
        assertEquals(List.of("已过有效期仍标「生效中」", "授信额度为零或负值", "授权区域缺失", "授权产品线缺失"), issues);
    }

    // ==================== checkOrder ====================

    @Test
    void 下单校验_无授权早退() {
        AuthorizationCalc.OrderCheckResult empty = AuthorizationCalc.checkOrder(
                List.of(), "华东", "整机", bd("10"), "new", null, TODAY, v -> BigDecimal.ZERO);
        assertNull(empty.getAuthId());
        assertEquals(List.of("无授权：该伙伴未取得任何经销授权"), empty.getIssues());
        AuthorizationCalc.OrderCheckResult nullList = AuthorizationCalc.checkOrder(
                null, "华东", "整机", bd("10"), "new", null, TODAY, v -> BigDecimal.ZERO);
        assertEquals(List.of("无授权：该伙伴未取得任何经销授权"), nullList.getIssues());
    }

    @Test
    void 下单校验_匹配首个覆盖区域产品线的授权() {
        // 第一条不覆盖，第二条覆盖 ⇒ 命中第二条（create_time DESC 由服务层保证）
        AuthorizationCalc.AuthView first = view(auth(1L, "active", "2026-01-01", "2026-12-31", "100"),
                List.of("华南"), List.of("配件"));
        AuthorizationCalc.AuthView second = view(auth(2L, "active", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        AuthorizationCalc.OrderCheckResult result = AuthorizationCalc.checkOrder(
                List.of(first, second), "华东", "整机", bd("10"), "new", null, TODAY, v -> BigDecimal.ZERO);
        assertEquals(2L, result.getAuthId());
        assertTrue(result.getIssues().isEmpty());
    }

    @Test
    void 下单校验_无覆盖时fallback首条并累积越区越线() {
        AuthorizationCalc.AuthView only = view(auth(1L, "active", "2026-01-01", "2026-12-31", "100"),
                List.of("华南"), List.of("配件"));
        AuthorizationCalc.OrderCheckResult result = AuthorizationCalc.checkOrder(
                List.of(only), "华东", "整机", bd("10"), "new", null, TODAY, v -> BigDecimal.ZERO);
        assertEquals(1L, result.getAuthId());
        assertEquals(List.of(
                "越区：「华东」不在授权区域（华南）",
                "越产品线：「整机」不在授权产品线（配件）"), result.getIssues());
    }

    @Test
    void 下单校验_越区文案多区域用斜杠分隔() {
        AuthorizationCalc.AuthView v = view(auth(1L, "active", "2026-01-01", "2026-12-31", "100"),
                List.of("华南", "华北"), List.of("整机"));
        AuthorizationCalc.OrderCheckResult result = AuthorizationCalc.checkOrder(
                List.of(v), "华东", "整机", bd("10"), "new", null, TODAY, x -> BigDecimal.ZERO);
        assertEquals(List.of("越区：「华东」不在授权区域（华南 / 华北）"), result.getIssues());
    }

    @Test
    void 下单校验_暂停与终止() {
        AuthorizationCalc.AuthView suspended = view(auth(1L, "suspended", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权已暂停：暂停期间禁止下单"),
                AuthorizationCalc.checkOrder(List.of(suspended), "华东", "整机", bd("10"), "new", null, TODAY,
                        x -> BigDecimal.ZERO).getIssues());
        AuthorizationCalc.AuthView terminated = view(auth(2L, "terminated", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权已终止：合作已结束"),
                AuthorizationCalc.checkOrder(List.of(terminated), "华东", "整机", bd("10"), "new", null, TODAY,
                        x -> BigDecimal.ZERO).getIssues());
    }

    @Test
    void 下单校验_过期状态与日期过期_未生效() {
        AuthorizationCalc.AuthView expiredStatus = view(auth(1L, "expired", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权已过期：有效期至 2026-12-31"),
                AuthorizationCalc.checkOrder(List.of(expiredStatus), "华东", "整机", bd("10"), "new", null, TODAY,
                        x -> BigDecimal.ZERO).getIssues());
        AuthorizationCalc.AuthView dateExpired = view(auth(2L, "active", "2026-01-01", "2026-11-15", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权已过期：有效期至 2026-11-15"),
                AuthorizationCalc.checkOrder(List.of(dateExpired), "华东", "整机", bd("10"), "new", null, TODAY,
                        x -> BigDecimal.ZERO).getIssues());
        AuthorizationCalc.AuthView notYet = view(auth(3L, "active", "2026-11-17", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权未生效：2026-11-17 起生效"),
                AuthorizationCalc.checkOrder(List.of(notYet), "华东", "整机", bd("10"), "new", null, TODAY,
                        x -> BigDecimal.ZERO).getIssues());
    }

    @Test
    void 下单校验_orderDate优先于today() {
        AuthorizationCalc.AuthView v = view(auth(1L, "active", "2026-01-01", "2026-11-15", "100"),
                List.of("华东"), List.of("整机"));
        // 订单日期在有效期内 ⇒ 不报过期
        assertTrue(AuthorizationCalc.checkOrder(List.of(v), "华东", "整机", bd("10"), "new",
                "2026-11-10", TODAY, x -> BigDecimal.ZERO).getIssues().isEmpty());
        // 订单日期晚于有效期 ⇒ 过期
        assertEquals(List.of("授权已过期：有效期至 2026-11-15"),
                AuthorizationCalc.checkOrder(List.of(v), "华东", "整机", bd("10"), "new",
                        "2026-11-16", TODAY, x -> BigDecimal.ZERO).getIssues());
    }

    @Test
    void 下单校验_new模式占用加本单超额() {
        AuthorizationCalc.AuthView v = view(auth(1L, "active", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        AuthorizationCalc.OrderCheckResult result = AuthorizationCalc.checkOrder(
                List.of(v), "华东", "整机", bd("30"), "new", null, TODAY, x -> bd("80"));
        assertEquals(List.of("超出授信额度：占用 80 + 本单 30 > 额度 100（万元）"), result.getIssues());
        // 恰好等于额度不拦
        assertTrue(AuthorizationCalc.checkOrder(List.of(v), "华东", "整机", bd("20"), "new", null, TODAY,
                x -> bd("80")).getIssues().isEmpty());
    }

    @Test
    void 下单校验_open模式只查占用_settled不查额度() {
        AuthorizationCalc.AuthView v = view(auth(1L, "active", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("超出授信额度：占用 120 > 额度 100（万元）"),
                AuthorizationCalc.checkOrder(List.of(v), "华东", "整机", bd("30"), "open", null, TODAY,
                        x -> bd("120")).getIssues());
        assertTrue(AuthorizationCalc.checkOrder(List.of(v), "华东", "整机", bd("999"), "settled", null, TODAY,
                x -> bd("120")).getIssues().isEmpty(), "settled 不查额度");
    }

    @Test
    void 下单校验_暂停或过期时不查额度_状态拦截优先() {
        AuthorizationCalc.AuthView suspended = view(auth(1L, "suspended", "2026-01-01", "2026-12-31", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权已暂停：暂停期间禁止下单"),
                AuthorizationCalc.checkOrder(List.of(suspended), "华东", "整机", bd("999"), "new", null, TODAY,
                        x -> bd("999")).getIssues(), "暂停单不再叠加超额噪音");
        AuthorizationCalc.AuthView expired = view(auth(2L, "active", "2026-01-01", "2026-11-15", "100"),
                List.of("华东"), List.of("整机"));
        assertEquals(List.of("授权已过期：有效期至 2026-11-15"),
                AuthorizationCalc.checkOrder(List.of(expired), "华东", "整机", bd("999"), "new", null, TODAY,
                        x -> bd("999")).getIssues());
    }

    @Test
    void 下单校验_多issues按demo顺序() {
        AuthorizationCalc.AuthView v = view(auth(1L, "suspended", "2026-01-01", "2026-12-31", "100"),
                List.of("华南"), List.of("配件"));
        List<String> issues = AuthorizationCalc.checkOrder(
                List.of(v), "华东", "整机", bd("10"), "new", null, TODAY, x -> BigDecimal.ZERO).getIssues();
        assertEquals(List.of(
                "越区：「华东」不在授权区域（华南）",
                "越产品线：「整机」不在授权产品线（配件）",
                "授权已暂停：暂停期间禁止下单"), issues);
    }

    // ==================== sumOpenAmount / num ====================

    @Test
    void 占用合计_null列表与null金额按0() {
        assertEquals(BigDecimal.ZERO, AuthorizationCalc.sumOpenAmount(null));
        assertEquals(BigDecimal.ZERO, AuthorizationCalc.sumOpenAmount(List.of()));
        FePartnerChannelOrder o1 = new FePartnerChannelOrder();
        o1.setAmount(bd("12.5"));
        FePartnerChannelOrder o2 = new FePartnerChannelOrder();
        o2.setAmount(null);
        FePartnerChannelOrder o3 = new FePartnerChannelOrder();
        o3.setAmount(bd("7.5"));
        assertEquals(bd("20.0"), AuthorizationCalc.sumOpenAmount(Arrays.asList(o1, o2, o3)));
    }

    @Test
    void 金额文案_去尾零与null兜底() {
        assertEquals("120", AuthorizationCalc.num(bd("120.00")));
        assertEquals("12.5", AuthorizationCalc.num(bd("12.50")));
        assertEquals("0", AuthorizationCalc.num(null));
        assertEquals("0", AuthorizationCalc.num(BigDecimal.ZERO));
    }

    // ==================== 测试辅助 ====================

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static FePartnerAuthorization auth(Long id, String status, String from, String to, String limit) {
        FePartnerAuthorization a = new FePartnerAuthorization();
        a.setId(id);
        a.setStatus(status);
        a.setValidFrom(from);
        a.setValidTo(to);
        a.setCreditLimit(bd(limit));
        return a;
    }

    private static AuthorizationCalc.AuthView view(FePartnerAuthorization a, List<String> regions, List<String> lines) {
        return new AuthorizationCalc.AuthView(a, regions, lines);
    }
}
