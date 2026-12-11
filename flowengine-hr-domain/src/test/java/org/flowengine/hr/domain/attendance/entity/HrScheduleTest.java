package org.flowengine.hr.domain.attendance.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * HrSchedule 实体领域规则测试（自 HrScheduleApplicationServiceImpl 收进的纯规则）。
 * 钉住：员工先于日期/班次必填、改期 null 守卫、创建缺省、revision 回退。
 * 班次存在性与同人同日查重需仓储，留在应用层（见 HrScheduleApplicationServiceImplTest）。
 */
@Tag("dev")
class HrScheduleTest {

    @Test
    void requireUser_null拒绝() {
        assertEquals("请选择员工",
                assertThrows(ServiceException.class, () -> HrSchedule.requireUser(null)).getMessage());
        HrSchedule.requireUser(1L);
    }

    @Test
    void requireDateAndShift_顺序日期先于班次() {
        assertEquals("请选择排班日期",
                assertThrows(ServiceException.class, () -> HrSchedule.requireDateAndShift(null, null)).getMessage());
        assertEquals("请选择班次",
                assertThrows(ServiceException.class,
                        () -> HrSchedule.requireDateAndShift(LocalDate.of(2026, 12, 14), null)).getMessage());
        HrSchedule.requireDateAndShift(LocalDate.of(2026, 12, 14), 2L);
    }

    @Test
    void changeWorkDate_null拒绝_合法覆盖() {
        HrSchedule schedule = new HrSchedule();
        schedule.setWorkDate(LocalDate.of(2026, 12, 14));
        assertEquals("请选择排班日期",
                assertThrows(ServiceException.class, () -> schedule.changeWorkDate(null)).getMessage());
        schedule.changeWorkDate(LocalDate.of(2026, 12, 15));
        assertEquals(LocalDate.of(2026, 12, 15), schedule.getWorkDate());
    }

    @Test
    void initForCreate_缺省与审计齐() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrSchedule schedule = new HrSchedule();
        schedule.initForCreate("9001", now);
        assertEquals("0", schedule.getDelFlag());
        assertEquals(0, schedule.getRevision());
        assertEquals("9001", schedule.getCreateBy());
        assertEquals("9001", schedule.getUpdateBy());
        assertEquals(now, schedule.getCreateTime());
        assertEquals(now, schedule.getUpdateTime());
    }

    @Test
    void fallbackRevision_null回退_显式覆盖() {
        HrSchedule schedule = new HrSchedule();
        schedule.setRevision(3);
        schedule.fallbackRevision(null);
        assertEquals(3, schedule.getRevision());
        schedule.fallbackRevision(7);
        assertEquals(7, schedule.getRevision());
    }

    @Test
    void markUpdated_只动更新审计() {
        LocalDateTime created = LocalDateTime.of(2026, 12, 1, 9, 0);
        LocalDateTime updated = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrSchedule schedule = new HrSchedule();
        schedule.initForCreate("9001", created);
        schedule.markUpdated("9002", updated);
        assertEquals("9001", schedule.getCreateBy());
        assertEquals(created, schedule.getCreateTime());
        assertEquals("9002", schedule.getUpdateBy());
        assertEquals(updated, schedule.getUpdateTime());
    }
}