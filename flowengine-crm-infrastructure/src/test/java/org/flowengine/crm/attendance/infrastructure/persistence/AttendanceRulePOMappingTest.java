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
 * {@link AttendanceRulePO} 表映射反射锁定（冻结区：只锁现状）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceRulePO 表映射锁定")
class AttendanceRulePOMappingTest {

    @Test
    @DisplayName("表名 attendance_rule，主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(AttendanceRulePO.class, "attendance_rule");
        assertId(AttendanceRulePO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：14 字段（工作时间字符串列 + 允许迟到/早退分钟 Integer），列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(AttendanceRulePO.class, expected(
                "id", Long.class,
                "ruleName", String.class,
                "workStartTime", String.class,
                "workEndTime", String.class,
                "lateAllowMinutes", Integer.class,
                "earlyLeaveAllowMinutes", Integer.class,
                "enable", String.class,
                "groupId", Long.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class,
                "remark", String.class));
        assertNoColumnOverrides(AttendanceRulePO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(AttendanceRulePO.class);
    }
}