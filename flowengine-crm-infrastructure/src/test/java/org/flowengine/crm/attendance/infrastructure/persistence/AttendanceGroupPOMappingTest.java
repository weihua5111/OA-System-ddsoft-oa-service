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
 * {@link AttendanceGroupPO} 表映射反射锁定（冻结区：只锁现状）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceGroupPO 表映射锁定")
class AttendanceGroupPOMappingTest {

    @Test
    @DisplayName("表名 attendance_group，主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(AttendanceGroupPO.class, "attendance_group");
        assertId(AttendanceGroupPO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：11 字段（时间段用字符串列），列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(AttendanceGroupPO.class, expected(
                "id", Long.class,
                "groupName", String.class,
                "uuid", String.class,
                "startTime", String.class,
                "endTime", String.class,
                "enable", String.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class));
        assertNoColumnOverrides(AttendanceGroupPO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(AttendanceGroupPO.class);
    }
}