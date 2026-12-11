package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.CheckinGranularityEnum;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 打卡实体的领域规则测试。
 *
 * <p>这些规则原先散在 CheckinApplicationService 的 submit/updateCurrentValue 里，
 * 搬进实体后任何入口提交打卡都过同一套校验。本测试锁住搬迁后的行为与搬迁前
 * 逐字一致——包括异常文案、粒度缺省口径与「最新读数」判据。
 */
@Tag("dev")
class FeOkrCheckinTest {

    private FeOkrKeyResult kr() {
        return new FeOkrKeyResult().setId(1L).setObjectiveId(10L).setCycleId(88L)
                .setOwnerId(1001L).setDeptId(5L);
    }

    private FeOkrCheckin checkin() {
        return new FeOkrCheckin().setKeyResultId(1L).setCycleWeek(3)
                .setCurrentValue(new BigDecimal("50"));
    }

    // ---------- requireWeek ----------

    @Test
    void 周次为空或非正整数拒绝且文案一致() {
        assertEquals("打卡周次不能为空",
                assertThrows(ServiceException.class, () -> checkin().setCycleWeek(null).requireWeek()).getMessage());
        assertEquals("打卡周次必须大于 0",
                assertThrows(ServiceException.class, () -> checkin().setCycleWeek(0).requireWeek()).getMessage());
        assertEquals("打卡周次必须大于 0",
                assertThrows(ServiceException.class, () -> checkin().setCycleWeek(-1).requireWeek()).getMessage());
        assertDoesNotThrow(() -> checkin().setCycleWeek(1).requireWeek());
    }

    // ---------- resolveGranularity ----------

    @Test
    void 不传粒度按周卡处理() {
        assertEquals(CheckinGranularityEnum.WEEK, FeOkrCheckin.resolveGranularity(null));
        assertEquals(CheckinGranularityEnum.WEEK, FeOkrCheckin.resolveGranularity(""));
        assertEquals(CheckinGranularityEnum.WEEK, FeOkrCheckin.resolveGranularity("   "));
    }

    @Test
    void 合法粒度大小写不敏感() {
        assertEquals(CheckinGranularityEnum.WEEK, FeOkrCheckin.resolveGranularity("week"));
        assertEquals(CheckinGranularityEnum.DAY, FeOkrCheckin.resolveGranularity("day"));
        assertEquals(CheckinGranularityEnum.DAY, FeOkrCheckin.resolveGranularity("DAY"));
    }

    @Test
    void 非法粒度拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FeOkrCheckin.resolveGranularity("daily"));
        assertEquals("非法打卡粒度：daily（仅支持 week 周打卡 / day 日打卡）", ex.getMessage());
    }

    // ---------- validateConfidence ----------

    @Test
    void 信心度为空放行() {
        assertDoesNotThrow(() -> FeOkrCheckin.validateConfidence(null));
        assertDoesNotThrow(() -> FeOkrCheckin.validateConfidence(""));
        assertDoesNotThrow(() -> FeOkrCheckin.validateConfidence("   "));
    }

    @Test
    void 码表内信心度全部放行() {
        for (ConfidenceEnum item : ConfidenceEnum.values()) {
            assertDoesNotThrow(() -> FeOkrCheckin.validateConfidence(item.getCode()));
        }
    }

    @Test
    void 非法信心度拒绝且文案一致() {
        assertEquals("非法信心度：pretty_good",
                assertThrows(ServiceException.class,
                        () -> FeOkrCheckin.validateConfidence("pretty_good")).getMessage());
    }

    // ---------- isFreshestReading ----------

    @Test
    void 无历史记录视为最新() {
        assertTrue(FeOkrCheckin.isFreshestReading(List.of(), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void 历史日期全为空视为最新() {
        List<FeOkrCheckin> history = List.of(new FeOkrCheckin(), new FeOkrCheckin());
        assertTrue(FeOkrCheckin.isFreshestReading(history, LocalDate.of(2026, 12, 1)));
    }

    @Test
    void 不早于历史最大日期才算最新() {
        List<FeOkrCheckin> history = List.of(
                new FeOkrCheckin().setCheckinDate(LocalDate.of(2026, 12, 1)),
                new FeOkrCheckin().setCheckinDate(LocalDate.of(2026, 12, 5)),
                new FeOkrCheckin()); // 脏数据：无日期，不参与比较
        assertTrue(FeOkrCheckin.isFreshestReading(history, LocalDate.of(2026, 12, 5)), "同一天算最新");
        assertTrue(FeOkrCheckin.isFreshestReading(history, LocalDate.of(2026, 12, 8)), "更新的读数算最新");
        assertFalse(FeOkrCheckin.isFreshestReading(history, LocalDate.of(2026, 12, 3)),
                "补记过去的日卡不是最新，不得把当前值冲回旧读数");
    }

    // ---------- initForSubmit ----------

    @Test
    void 周卡继承归属并补缺省值() {
        FeOkrCheckin c = checkin().setObjectiveId(999L).setCycleId(999L)
                .setCheckinDate(null).setBlockerFlag(null).setOwnerId(null).setDeptId(null);
        c.initForSubmit(kr(), CheckinGranularityEnum.WEEK);
        assertEquals(10L, c.getObjectiveId(), "归属由 KR 决定，调用方传入的其它目标要被覆盖");
        assertEquals(88L, c.getCycleId());
        assertEquals("0", c.getDelFlag());
        assertEquals("week", c.getGranularity());
        assertEquals(3, c.getCycleWeek(), "周卡保留真实周次");
        assertEquals(LocalDate.now(), c.getCheckinDate(), "缺省打卡日取今天");
        assertEquals("0", c.getBlockerFlag());
        assertEquals(1001L, c.getOwnerId(), "负责人缺省随 KR");
        assertEquals(5L, c.getDeptId(), "部门缺省随 KR");
    }

    @Test
    void 显式传入的缺省字段不被覆盖() {
        LocalDate theDay = LocalDate.of(2026, 12, 1);
        FeOkrCheckin c = checkin().setCheckinDate(theDay).setBlockerFlag("1")
                .setOwnerId(2002L).setDeptId(7L);
        c.initForSubmit(kr(), CheckinGranularityEnum.WEEK);
        assertEquals(theDay, c.getCheckinDate());
        assertEquals("1", c.getBlockerFlag());
        assertEquals(2002L, c.getOwnerId());
        assertEquals(7L, c.getDeptId());
    }

    @Test
    void 日卡不占周次格子且粒度落小写码() {
        FeOkrCheckin c = checkin().setCycleWeek(5);
        c.initForSubmit(kr(), CheckinGranularityEnum.DAY);
        assertEquals(FeOkrCheckin.DAY_CYCLE_WEEK, c.getCycleWeek(), "日卡周次恒 0，即使调用方带了真实周次");
        assertEquals(0, c.getCycleWeek());
        assertEquals("day", c.getGranularity(), "落库统一小写 code，脏 casing 不得发散");
    }
}