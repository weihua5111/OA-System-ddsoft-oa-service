package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 计划实体的领域规则测试。锁住标题归一化与上限、日期顺序、负责人必填、
 * 归属继承与创建缺省。异常文案与搬迁前逐字一致。
 */
@Tag("dev")
class FeOkrPlanTest {

    private FeOkrKeyResult kr() {
        return new FeOkrKeyResult().setId(1L).setObjectiveId(10L).setCycleId(88L)
                .setOwnerId(1001L).setDeptId(5L);
    }

    // ---------- requireValidTitle ----------

    @Test
    void 标题trim后非空且不超200字() {
        assertEquals("接口联调", FeOkrPlan.requireValidTitle("  接口联调  "));
        assertEquals("计划标题不能为空",
                assertThrows(ServiceException.class, () -> FeOkrPlan.requireValidTitle(null)).getMessage());
        assertEquals("计划标题不能为空",
                assertThrows(ServiceException.class, () -> FeOkrPlan.requireValidTitle("   ")).getMessage());
        assertEquals("计划标题长度不能超过 200 字",
                assertThrows(ServiceException.class,
                        () -> FeOkrPlan.requireValidTitle("a".repeat(201))).getMessage());
        assertEquals(200, FeOkrPlan.requireValidTitle("a".repeat(200)).length());
    }

    // ---------- validateDateRange ----------

    @Test
    void 起止倒挂拒绝只给一侧放行() {
        assertEquals("计划开始时间不能晚于结束时间",
                assertThrows(ServiceException.class,
                        () -> FeOkrPlan.validateDateRange(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1))).getMessage());
        assertDoesNotThrow(() -> FeOkrPlan.validateDateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10)));
        assertDoesNotThrow(() -> FeOkrPlan.validateDateRange(LocalDate.of(2026, 12, 10), null));
        assertDoesNotThrow(() -> FeOkrPlan.validateDateRange(null, LocalDate.of(2026, 12, 1)));
        assertDoesNotThrow(() -> FeOkrPlan.validateDateRange(null, null));
    }

    // ---------- requireOwner / inheritFrom / initForCreate ----------

    @Test
    void 负责人必填() {
        assertEquals("请选择计划负责人",
                assertThrows(ServiceException.class, () -> new FeOkrPlan().requireOwner()).getMessage());
        assertDoesNotThrow(() -> new FeOkrPlan().setOwnerId(1001L).requireOwner());
    }

    @Test
    void 归属继承自KR部门只补空() {
        FeOkrPlan p = new FeOkrPlan().setDeptId(null);
        p.inheritFrom(kr());
        assertEquals(1L, p.getKrId());
        assertEquals(10L, p.getObjectiveId());
        assertEquals(88L, p.getCycleId());
        assertEquals(5L, p.getDeptId());

        FeOkrPlan explicit = new FeOkrPlan().setDeptId(7L);
        explicit.inheritFrom(kr());
        assertEquals(7L, explicit.getDeptId(), "显式部门不被覆盖");
    }

    @Test
    void 创建缺省排序0与未删除只补空() {
        FeOkrPlan p = new FeOkrPlan();
        p.initForCreate();
        assertEquals(0, p.getSortOrder());
        assertEquals("0", p.getDelFlag());

        FeOkrPlan explicit = new FeOkrPlan().setSortOrder(3);
        explicit.initForCreate();
        assertEquals(3, explicit.getSortOrder());
    }
}