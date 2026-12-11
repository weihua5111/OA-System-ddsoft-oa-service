package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 周期实体的领域规则测试。
 *
 * <p>这些规则原先散在 CycleApplicationService 的 create/update/changeStatus 里，
 * 归档判断还在另外五个服务各写一遍。搬进实体后全 okr 共用同一谓词与同一套校验。
 * 本测试锁住搬迁后的行为与搬迁前逐字一致——包括异常文案与周次推算边界。
 */
@Tag("dev")
class FeOkrCycleTest {

    private FeOkrCycle cycle() {
        return new FeOkrCycle()
                .setCycleName("2026Q1")
                .setCycleType("quarter")
                .setStartDate(LocalDate.of(2026, 1, 1))
                .setEndDate(LocalDate.of(2026, 3, 31));
    }

    // ---------- calcWeekCount ----------

    @Test
    void 周次向上取整且含首尾两天() {
        // 90 天 / 7 = 12.857 → 13
        assertEquals(13, FeOkrCycle.calcWeekCount(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
        // 96 天 → 14（13 周 + 5 天必须多算一周，否则最后一周打卡落在周期外）
        assertEquals(14, FeOkrCycle.calcWeekCount(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 6)));
    }

    @Test
    void 单日周期算1周不是0周() {
        assertEquals(1, FeOkrCycle.calcWeekCount(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1)));
    }

    @Test
    void 跨年周期按实际天数推算() {
        // 2026-12-28 ~ 2027-01-03 共 7 天 → 1 周
        assertEquals(1, FeOkrCycle.calcWeekCount(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)));
    }

    @Test
    void 起止为空或倒挂拒绝且文案一致() {
        assertEquals("周期起止日期不能为空",
                assertThrows(ServiceException.class,
                        () -> FeOkrCycle.calcWeekCount(null, LocalDate.of(2026, 1, 1))).getMessage());
        assertEquals("周期起止日期不能为空",
                assertThrows(ServiceException.class,
                        () -> FeOkrCycle.calcWeekCount(LocalDate.of(2026, 1, 1), null)).getMessage());
        assertEquals("结束日期不能早于开始日期",
                assertThrows(ServiceException.class,
                        () -> FeOkrCycle.calcWeekCount(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 1, 1))).getMessage());
    }

    // ---------- isArchived / requireMutable ----------

    @Test
    void 归档判定只认archived码() {
        assertTrue(cycle().setStatus(CycleStatusEnum.ARCHIVED.getCode()).isArchived());
        assertFalse(cycle().setStatus(CycleStatusEnum.DRAFT.getCode()).isArchived());
        assertFalse(cycle().setStatus(CycleStatusEnum.ACTIVE.getCode()).isArchived());
        assertFalse(cycle().setStatus(CycleStatusEnum.SCORING.getCode()).isArchived());
    }

    @Test
    void 空值与未知码不判归档() {
        // ofCode 对未知码回落 DRAFT：脏数据不得被误判为归档而锁死写入口，
        // 也不得被误判为未归档——两种旧写法（ofCode==ARCHIVED 与 code.equals）在此必须等价
        assertFalse(cycle().setStatus(null).isArchived());
        assertFalse(cycle().setStatus("unknown").isArchived());
        assertFalse(cycle().setStatus("ARCHIVED").isArchived(), "码表是小写，大写脏值不等于归档");
    }

    @Test
    void 归档周期不可修改且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> cycle().setStatus(CycleStatusEnum.ARCHIVED.getCode()).requireMutable());
        assertEquals("周期已归档，归档后不可修改", ex.getMessage());
        assertDoesNotThrow(() -> cycle().setStatus(CycleStatusEnum.ACTIVE.getCode()).requireMutable());
    }

    // ---------- requireName ----------

    @Test
    void 名称为空或空白拒绝且文案一致() {
        for (String bad : new String[]{null, "", "   "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> cycle().setCycleName(bad).requireName());
            assertEquals("周期名称不能为空", ex.getMessage());
        }
    }

    // ---------- initForCreate ----------

    @Test
    void 创建时推算周次并补缺省值() {
        FeOkrCycle c = cycle();
        c.initForCreate();
        assertEquals(13, c.getWeekCount());
        assertEquals(CycleStatusEnum.DRAFT.getCode(), c.getStatus());
        assertEquals("0", c.getIsCurrent());
        assertEquals("0", c.getDelFlag());
    }

    @Test
    void 显式状态与当前标记不被覆盖() {
        FeOkrCycle c = cycle().setStatus(CycleStatusEnum.ACTIVE.getCode()).setIsCurrent("1");
        c.initForCreate();
        assertEquals(CycleStatusEnum.ACTIVE.getCode(), c.getStatus());
        assertEquals("1", c.getIsCurrent());
    }

    // ---------- applyDateRange ----------

    @Test
    void 起止齐备时变更日期并重算周次() {
        FeOkrCycle c = cycle();
        c.initForCreate();
        c.applyDateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 6));
        assertEquals(LocalDate.of(2026, 4, 6), c.getEndDate());
        assertEquals(14, c.getWeekCount(), "日期改了周次必须跟着改，否则打卡日历立即错位");
    }

    @Test
    void 只给一侧日期不动区间() {
        FeOkrCycle c = cycle();
        c.initForCreate();
        c.applyDateRange(null, LocalDate.of(2026, 6, 30));
        assertEquals(LocalDate.of(2026, 3, 31), c.getEndDate());
        assertEquals(13, c.getWeekCount());
        c.applyDateRange(LocalDate.of(2026, 2, 1), null);
        assertEquals(LocalDate.of(2026, 1, 1), c.getStartDate());
    }

    @Test
    void 倒挂区间拒绝且不留半状态() {
        FeOkrCycle c = cycle();
        c.initForCreate();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> c.applyDateRange(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 1, 1)));
        assertEquals("结束日期不能早于开始日期", ex.getMessage());
        assertEquals(LocalDate.of(2026, 1, 1), c.getStartDate(), "校验失败不得改日期");
        assertEquals(13, c.getWeekCount());
    }

    // ---------- applyUpdateFrom ----------

    @Test
    void 编辑覆盖展示与归属字段但不动状态与当前标记() {
        FeOkrCycle exist = cycle().setStatus(CycleStatusEnum.ACTIVE.getCode()).setIsCurrent("1");
        exist.initForCreate();
        FeOkrCycle patch = new FeOkrCycle()
                .setCycleName("2026 第一季度").setCycleCode("Q1").setCycleType("quarter")
                .setRemark("备注").setDeptId(5L)
                .setStatus(CycleStatusEnum.ARCHIVED.getCode()).setIsCurrent("0");
        exist.applyUpdateFrom(patch);
        assertEquals("2026 第一季度", exist.getCycleName());
        assertEquals("Q1", exist.getCycleCode());
        assertEquals("备注", exist.getRemark());
        assertEquals(5L, exist.getDeptId());
        assertEquals(CycleStatusEnum.ACTIVE.getCode(), exist.getStatus(), "状态只能走状态机，编辑不得绕过");
        assertEquals("1", exist.getIsCurrent(), "当前标记只能走「设为当前」入口，编辑不得绕过");
    }

    @Test
    void 编辑时名称必填先于日期校验() {
        FeOkrCycle exist = cycle();
        FeOkrCycle patch = new FeOkrCycle().setCycleName("  ")
                .setStartDate(LocalDate.of(2026, 3, 31)).setEndDate(LocalDate.of(2026, 1, 1));
        assertEquals("周期名称不能为空",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(patch)).getMessage());
    }

    // ---------- transitionTo ----------

    @Test
    void 逐级流转放行并返回旧状态() {
        FeOkrCycle c = cycle().setStatus(CycleStatusEnum.DRAFT.getCode());
        assertEquals(CycleStatusEnum.DRAFT, c.transitionTo(CycleStatusEnum.ACTIVE));
        assertEquals(CycleStatusEnum.ACTIVE.getCode(), c.getStatus());
        assertEquals(CycleStatusEnum.ACTIVE, c.transitionTo(CycleStatusEnum.SCORING));
        assertEquals(CycleStatusEnum.SCORING, c.transitionTo(CycleStatusEnum.ARCHIVED));
        assertEquals(CycleStatusEnum.ARCHIVED.getCode(), c.getStatus());
    }

    @Test
    void 原地流转放行() {
        FeOkrCycle c = cycle().setStatus(CycleStatusEnum.ACTIVE.getCode());
        assertEquals(CycleStatusEnum.ACTIVE, c.transitionTo(CycleStatusEnum.ACTIVE));
    }

    @Test
    void 目标状态为空拒绝且文案一致() {
        FeOkrCycle c = cycle().setStatus(CycleStatusEnum.DRAFT.getCode());
        assertEquals("目标状态不能为空",
                assertThrows(ServiceException.class, () -> c.transitionTo(null)).getMessage());
        assertEquals(CycleStatusEnum.DRAFT.getCode(), c.getStatus(), "校验失败不得改状态");
    }

    @Test
    void 跳级与回退拒绝且文案带两端标签() {
        FeOkrCycle c = cycle().setStatus(CycleStatusEnum.DRAFT.getCode());
        ServiceException skip = assertThrows(ServiceException.class,
                () -> c.transitionTo(CycleStatusEnum.SCORING));
        assertEquals("周期状态不允许从「草稿」变更为「评分中」", skip.getMessage());

        FeOkrCycle archived = cycle().setStatus(CycleStatusEnum.ARCHIVED.getCode());
        ServiceException back = assertThrows(ServiceException.class,
                () -> archived.transitionTo(CycleStatusEnum.ACTIVE));
        assertEquals("周期状态不允许从「已归档」变更为「进行中」", back.getMessage());
        assertEquals(CycleStatusEnum.ARCHIVED.getCode(), archived.getStatus(), "被拒的流转不得改状态");
    }
}