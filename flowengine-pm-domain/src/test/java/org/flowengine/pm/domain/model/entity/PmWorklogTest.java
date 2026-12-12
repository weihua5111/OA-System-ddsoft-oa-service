package org.flowengine.pm.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 工时实体纯规则测试：校验顺序（空→绝对值上限→符号）、状态守卫文案逐字、
 * 12h 硬限/8h 软限边界与文案、创建缺省与红冲副本。
 */
@Tag("dev")
class PmWorklogTest {

    private PmWorklog log(String status) {
        PmWorklog w = new PmWorklog();
        w.setId(901L);
        w.setStatus(status);
        return w;
    }

    private String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- validateHours：顺序与边界 ----------

    @Test
    void 工时_空值先于其他校验拒绝() {
        assertEquals("工时不能为空", messageOf(() -> PmWorklog.validateHours(null, false)));
        assertEquals("工时不能为空", messageOf(() -> PmWorklog.validateHours(null, true)));
    }

    @Test
    void 工时_绝对值超24先于符号校验拒绝() {
        assertEquals("单条工时不能超过 24 小时", messageOf(() -> PmWorklog.validateHours(new BigDecimal("25"), false)));
        assertEquals("单条工时不能超过 24 小时", messageOf(() -> PmWorklog.validateHours(new BigDecimal("-25"), true)));
        assertEquals("单条工时不能超过 24 小时", messageOf(() -> PmWorklog.validateHours(new BigDecimal("24.01"), false)));
    }

    void 工时_24为合法边界() {
        assertDoesNotThrow(() -> {
            PmWorklog.validateHours(new BigDecimal("24"), false);
            PmWorklog.validateHours(new BigDecimal("-24"), true);
        });
    }

    @Test
    void 工时_正常单必须为正() {
        assertEquals("工时必须大于 0", messageOf(() -> PmWorklog.validateHours(BigDecimal.ZERO, false)));
        assertEquals("工时必须大于 0", messageOf(() -> PmWorklog.validateHours(new BigDecimal("-1"), false)));
    }

    @Test
    void 工时_红冲单必须为负() {
        assertEquals("红冲单工时必须为负数", messageOf(() -> PmWorklog.validateHours(BigDecimal.ZERO, true)));
        assertEquals("红冲单工时必须为负数", messageOf(() -> PmWorklog.validateHours(new BigDecimal("2"), true)));
    }

    // ---------- 日期 ----------

    @Test
    void 日期_今天合法明天拒绝() {
        PmWorklog.requireNotFutureDate(LocalDate.now());
        assertEquals("工作日期不能是未来日期",
                messageOf(() -> PmWorklog.requireNotFutureDate(LocalDate.now().plusDays(1))));
    }

    // ---------- 状态守卫 ----------

    @Test
    void 提交_草稿与已驳回放行其余拒绝带编号() {
        log("draft").requireSubmittable();
        log("rejected").requireSubmittable();
        assertEquals("只有草稿或已驳回工时可提交（#901）", messageOf(() -> log("submitted").requireSubmittable()));
        assertEquals("只有草稿或已驳回工时可提交（#901）", messageOf(() -> log("approved").requireSubmittable()));
    }

    @Test
    void 审批_仅已提交放行() {
        log("submitted").requireApprovable();
        assertEquals("只有已提交工时可审批（#901）", messageOf(() -> log("draft").requireApprovable()));
        assertEquals("只有已提交工时可审批（#901）", messageOf(() -> log("approved").requireApprovable()));
    }

    @Test
    void 红冲_仅已通过放行() {
        log("approved").requireRedFlushable();
        assertEquals("只有已通过的工时可红冲", messageOf(() -> log("submitted").requireRedFlushable()));
        assertEquals("只有已通过的工时可红冲", messageOf(() -> log("draft").requireRedFlushable()));
    }

    @Test
    void 改删_草稿与已驳回放行其余拒绝() {
        log("draft").requireEditableStatus();
        log("rejected").requireEditableStatus();
        assertEquals("已提交或已通过的工时不可修改/删除", messageOf(() -> log("submitted").requireEditableStatus()));
        assertEquals("已提交或已通过的工时不可修改/删除", messageOf(() -> log("approved").requireEditableStatus()));
    }

    // ---------- 日限 ----------

    @Test
    void 日硬限_12放行超出拒绝且文案分入口() {
        PmWorklog.requireWithinDayHardLimit(new BigDecimal("12"), "记录");
        assertEquals("当日工时合计 12.01h，超过 12 小时硬限，无法记录",
                messageOf(() -> PmWorklog.requireWithinDayHardLimit(new BigDecimal("12.01"), "记录")));
        assertEquals("当日工时合计 14h，超过 12 小时硬限，无法保存",
                messageOf(() -> PmWorklog.requireWithinDayHardLimit(new BigDecimal("14.0"), "保存")));
    }

    @Test
    void 日软限_8以内无提示超出返回完整文案() {
        assertNull(PmWorklog.daySoftLimitMessage(new BigDecimal("8")));
        assertEquals("记录成功，但当日工时合计已达 8.5 小时（超过 8 小时），请注意工作负荷",
                PmWorklog.daySoftLimitMessage(new BigDecimal("8.50")));
    }

    // ---------- 创建缺省 / 红冲副本 ----------

    @Test
    void 创建_缺省dev草稿零版并继承归属() {
        PmWorklog cmd = new PmWorklog();
        cmd.setProjectId(100L);
        cmd.setTaskId(500L);
        cmd.setWorkDate(LocalDate.now());
        cmd.setHours(new BigDecimal("4"));
        cmd.setRemark("备注");

        PmWorklog created = PmWorklog.forCreate(cmd, 1L, "管理员");

        assertEquals(100L, created.getProjectId());
        assertEquals(500L, created.getTaskId());
        assertEquals(1L, created.getUserId());
        assertEquals("管理员", created.getUserName());
        assertEquals("dev", created.getWorkType());
        assertEquals("draft", created.getStatus());
        assertEquals(0, created.getVersion());
        assertEquals("备注", created.getRemark());
        assertNull(created.getId());
    }

    @Test
    void 创建_显式工作类型保留() {
        PmWorklog cmd = new PmWorklog();
        cmd.setWorkType("test");
        assertEquals("test", PmWorklog.forCreate(cmd, 1L, "管理员").getWorkType());
    }

    @Test
    void 红冲副本_负数草稿带原单引用() {
        PmWorklog original = log("approved");
        original.setId(900L);
        original.setProjectId(100L);
        original.setTaskId(500L);
        original.setUserId(2L);
        original.setUserName("张三");
        original.setWorkDate(LocalDate.now());
        original.setHours(new BigDecimal("4"));
        original.setWorkType("dev");

        PmWorklog flush = original.redFlushCopy();

        assertEquals(new BigDecimal("-4"), flush.getHours());
        assertEquals("draft", flush.getStatus());
        assertEquals(900L, flush.getRedFlushOf());
        assertEquals("红冲 #900", flush.getRemark());
        assertEquals(0, flush.getVersion());
        assertEquals(2L, flush.getUserId());
        assertEquals("张三", flush.getUserName());
        assertEquals(original.getWorkDate(), flush.getWorkDate());
        assertNull(flush.getId());
        assertEquals(new BigDecimal("4"), original.getHours(), "原记录不动");
    }
}