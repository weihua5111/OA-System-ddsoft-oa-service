package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务工单 SLA 纯计算契约口径测试（契约 05 卷 §5.4，真源 demo/service.ts 派生函数）。
 * 20261116-chenweihua：钉住响应/解决截止推算、超时严格大于边界、已受理不追溯、
 * 待反馈不豁免、历史超时留痕、剩余小时取动作时点与四舍五入、sla 三态与 25% 临期窗口（§5.13）。
 */
@Tag("dev")
@Tag("local")
class ServiceCalcTest {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // ==================== ① 截止时刻推算 ====================

    @Test
    void 截止时刻_按优先级时限推算() {
        FePartnerServiceTicket urgent = ticket("urgent", "open", "2026-11-16 10:00");
        assertEquals("2026-11-16 12:00", ServiceCalc.formatMinute(ServiceCalc.responseDue(urgent)), "紧急响应 2h");
        assertEquals("2026-11-17 10:00", ServiceCalc.formatMinute(ServiceCalc.resolveDue(urgent)), "紧急解决 24h");

        FePartnerServiceTicket high = ticket("high", "open", "2026-11-16 10:00");
        assertEquals("2026-11-16 18:00", ServiceCalc.formatMinute(ServiceCalc.responseDue(high)), "高响应 8h");
        assertEquals("2026-11-19 10:00", ServiceCalc.formatMinute(ServiceCalc.resolveDue(high)), "高解决 72h");

        FePartnerServiceTicket medium = ticket("medium", "open", "2026-11-16 10:00");
        assertEquals("2026-11-17 10:00", ServiceCalc.formatMinute(ServiceCalc.responseDue(medium)), "中响应 24h");
        assertEquals("2026-11-23 10:00", ServiceCalc.formatMinute(ServiceCalc.resolveDue(medium)), "中解决 168h");

        FePartnerServiceTicket low = ticket("low", "open", "2026-11-16 10:00");
        assertEquals("2026-11-18 10:00", ServiceCalc.formatMinute(ServiceCalc.responseDue(low)), "低响应 48h");
        assertEquals("2026-11-30 10:00", ServiceCalc.formatMinute(ServiceCalc.resolveDue(low)), "低解决 336h");
    }

    // ==================== ② 响应超时 ====================

    @Test
    void 响应超时_严格大于边界与已受理不追溯() {
        FePartnerServiceTicket t = ticket("urgent", "open", "2026-11-16 10:00");
        assertFalse(ServiceCalc.isResponseOverdue(t, at("2026-11-16 11:59")), "未到截止不超时");
        assertFalse(ServiceCalc.isResponseOverdue(t, at("2026-11-16 12:00")), "恰在截止不超时（demo 严格大于）");
        assertTrue(ServiceCalc.isResponseOverdue(t, at("2026-11-16 12:01")), "过截止即超时");

        t.setRespondedAt("2026-11-16 13:00");
        assertFalse(ServiceCalc.isResponseOverdue(t, at("2026-11-17 00:00")), "历史已受理的不追溯");
    }

    // ==================== ③ 解决超时 ====================

    @Test
    void 解决超时_待反馈不豁免与终态停止() {
        FePartnerServiceTicket t = ticket("urgent", "processing", "2026-11-16 10:00");
        assertFalse(ServiceCalc.isResolveOverdue(t, at("2026-11-17 10:00")), "恰在截止不超时");
        assertTrue(ServiceCalc.isResolveOverdue(t, at("2026-11-17 10:01")), "过截止即超时");

        t.setStatus("pending");
        assertTrue(ServiceCalc.isResolveOverdue(t, at("2026-11-17 10:01")), "待伙伴反馈不豁免、不暂停计时");

        t.setStatus("resolved");
        assertFalse(ServiceCalc.isResolveOverdue(t, at("2026-11-18 00:00")), "已解决停止计时");
        t.setStatus("closed");
        assertFalse(ServiceCalc.isResolveOverdue(t, at("2026-11-18 00:00")), "已关闭停止计时");
    }

    // ==================== ④ 历史解决超时留痕 ====================

    @Test
    void 历史解决超时_留痕不抹除() {
        FePartnerServiceTicket t = ticket("urgent", "resolved", "2026-11-16 10:00");
        assertFalse(ServiceCalc.wasResolveOverdue(t), "未解决无留痕");

        t.setResolvedAt("2026-11-17 09:59");
        assertFalse(ServiceCalc.wasResolveOverdue(t), "提前解决不超时");
        t.setResolvedAt("2026-11-17 10:00");
        assertFalse(ServiceCalc.wasResolveOverdue(t), "恰在截止解决不超时（严格大于）");
        t.setResolvedAt("2026-11-17 10:01");
        assertTrue(ServiceCalc.wasResolveOverdue(t), "晚于截止解决留痕");
    }

    // ==================== ⑤ 剩余小时 ====================

    @Test
    void 剩余小时_动作时点留痕与四舍五入() {
        FePartnerServiceTicket t = ticket("urgent", "open", "2026-11-16 10:00");
        assertEquals(2L, ServiceCalc.responseRemainHours(t, at("2026-11-16 10:00")), "创建时点剩余 2h");
        assertEquals(-3L, ServiceCalc.responseRemainHours(t, at("2026-11-16 15:00")), "未受理超时负数");
        assertEquals(24L, ServiceCalc.resolveRemainHours(t, at("2026-11-16 10:00")), "解决剩余 24h");

        t.setRespondedAt("2026-11-16 13:00");
        assertEquals(-1L, ServiceCalc.responseRemainHours(t, at("2026-11-17 00:00")), "已受理取受理时点剩余，历史超时留痕");

        t.setStatus("resolved");
        t.setResolvedAt("2026-11-17 11:00");
        assertEquals(-1L, ServiceCalc.resolveRemainHours(t, at("2026-11-18 00:00")), "已解决取解决时点剩余");

        FePartnerServiceTicket round = ticket("urgent", "open", "2026-11-16 10:00");
        assertEquals(2L, ServiceCalc.responseRemainHours(round, at("2026-11-16 10:30")), "90min=1.5h 四舍五入 2");
        assertEquals(1L, ServiceCalc.responseRemainHours(round, at("2026-11-16 10:31")), "89min≈1.48h 四舍五入 1");
    }

    // ==================== ⑥ sla 三态与临期窗口 ====================

    @Test
    void sla三态_终态normal与超时overdue() {
        FePartnerServiceTicket t = ticket("urgent", "open", "2026-11-16 10:00");
        assertEquals("normal", ServiceCalc.sla(t, at("2026-11-16 10:00")), "刚创建余量充足");
        assertEquals("overdue", ServiceCalc.sla(t, at("2026-11-16 12:01")), "响应超时");

        t.setStatus("pending");
        assertEquals("overdue", ServiceCalc.sla(t, at("2026-11-17 10:01")), "解决超时（待反馈不豁免）");

        t.setStatus("resolved");
        assertEquals("normal", ServiceCalc.sla(t, at("2026-11-18 00:00")), "终态归 normal");
        t.setStatus("closed");
        assertEquals("normal", ServiceCalc.sla(t, at("2026-11-18 00:00")), "终态归 normal");
    }

    @Test
    void sla临期_剩余不超过窗口四分之一() {
        FePartnerServiceTicket urgent = ticket("urgent", "open", "2026-11-16 10:00");
        assertEquals("normal", ServiceCalc.sla(urgent, at("2026-11-16 11:29")), "响应剩余 31min > 30min 窗口");
        assertEquals("due", ServiceCalc.sla(urgent, at("2026-11-16 11:30")), "响应剩余恰 30min=2h×25% 临期");
        assertEquals("due", ServiceCalc.sla(urgent, at("2026-11-16 12:00")), "恰在截止未超时仍临期");

        FePartnerServiceTicket medium = ticket("medium", "open", "2026-11-16 10:00");
        assertEquals("normal", ServiceCalc.sla(medium, at("2026-11-16 16:00")), "响应剩余 18h > 6h 窗口");
        assertEquals("due", ServiceCalc.sla(medium, at("2026-11-17 04:00")), "响应剩余恰 6h=24h×25% 临期");

        FePartnerServiceTicket responded = ticket("urgent", "processing", "2026-11-16 10:00");
        responded.setRespondedAt("2026-11-16 11:00");
        assertEquals("normal", ServiceCalc.sla(responded, at("2026-11-16 13:00")), "已受理响应计时停止，解决余量充足");
        assertEquals("due", ServiceCalc.sla(responded, at("2026-11-17 04:00")), "解决剩余恰 6h=24h×25% 临期");
    }

    // ==================== ⑦ 非法输入防御 ====================

    @Test
    void 非法输入_派生计算不抛错() {
        FePartnerServiceTicket t = ticket("urgent", "open", "不是时间");
        assertNull(ServiceCalc.responseDue(t), "createdAt 非法截止为 null");
        assertNull(ServiceCalc.resolveDue(t));
        assertFalse(ServiceCalc.isResponseOverdue(t, at("2026-11-16 12:00")));
        assertFalse(ServiceCalc.isResolveOverdue(t, at("2026-11-16 12:00")));
        assertFalse(ServiceCalc.wasResolveOverdue(t));
        assertEquals(0L, ServiceCalc.responseRemainHours(t, at("2026-11-16 12:00")));
        assertEquals(0L, ServiceCalc.resolveRemainHours(t, at("2026-11-16 12:00")));
        assertEquals("normal", ServiceCalc.sla(t, at("2026-11-16 12:00")));

        FePartnerServiceTicket unknown = ticket("unknown", "open", "2026-11-16 10:00");
        assertNull(ServiceCalc.responseDue(unknown), "优先级未知截止为 null");
        assertEquals("normal", ServiceCalc.sla(unknown, at("2026-11-16 12:00")));

        assertNull(ServiceCalc.parseMinute(null));
        assertNull(ServiceCalc.parseMinute(" "));
        assertNull(ServiceCalc.parseMinute("2026-11-16"));
        assertNull(ServiceCalc.formatMinute(null));
    }

    // ==================== 测试辅助 ====================

    private static FePartnerServiceTicket ticket(String priority, String status, String createdAt) {
        FePartnerServiceTicket t = new FePartnerServiceTicket();
        t.setId(1L);
        t.setTicketNo("TK-2026-0001");
        t.setPartnerId(1L);
        t.setCategory("quality");
        t.setPriority(priority);
        t.setTitle("测试工单");
        t.setDesc("测试描述");
        t.setStatus(status);
        t.setCreatedAt(createdAt);
        t.setKbIds("[]");
        return t;
    }

    private static LocalDateTime at(String minute) {
        return LocalDateTime.parse(minute, MINUTE);
    }
}