package org.flowengine.crm.attendance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock.assertAuditFillAndLogic;
import static org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock.assertFieldSet;
import static org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock.assertId;
import static org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock.assertNoColumnOverrides;
import static org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock.assertTable;
import static org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock.expected;

/**
 * {@link AttendanceDailySummaryPO} 表映射反射锁定（冻结区：只锁现状）。
 *
 * <p>absent 字段是 jsqlparser 5.2 保留字列，字段名与类型逐字锁住，
 * 任何改名/删列都会破坏 Mapper 侧 SELECT * 的 workaround 前提。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceDailySummaryPO 表映射锁定")
class AttendanceDailySummaryPOMappingTest {

    @Test
    @DisplayName("表名 attendance_daily_summary，主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(AttendanceDailySummaryPO.class, "attendance_daily_summary");
        assertId(AttendanceDailySummaryPO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：18 字段含 absent 保留字列，列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(AttendanceDailySummaryPO.class, expected(
                "id", Long.class,
                "userId", Long.class,
                "checkDate", String.class,
                "checkInTime", String.class,
                "checkOutTime", String.class,
                "checkInStatus", String.class,
                "checkOutStatus", String.class,
                "locationId", Long.class,
                "groupId", Long.class,
                "absent", String.class,
                "lateMinutes", Integer.class,
                "earlyLeaveMinutes", Integer.class,
                "completeCheck", String.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class));
        assertNoColumnOverrides(AttendanceDailySummaryPO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(AttendanceDailySummaryPO.class);
    }
}