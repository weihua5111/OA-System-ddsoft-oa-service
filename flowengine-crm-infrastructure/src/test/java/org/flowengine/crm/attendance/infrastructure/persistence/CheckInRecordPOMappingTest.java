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
 * {@link CheckInRecordPO} 表映射反射锁定（冻结区：只锁现状）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CheckInRecordPO 表映射锁定")
class CheckInRecordPOMappingTest {

    @Test
    @DisplayName("表名 attendance_checkin_record，主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(CheckInRecordPO.class, "attendance_checkin_record");
        assertId(CheckInRecordPO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：27 字段（冗余 userName/deptName/shiftName 等快照列），列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(CheckInRecordPO.class, expected(
                "id", Long.class,
                "locationId", Long.class,
                "ruleId", Long.class,
                "groupId", Long.class,
                "userId", Long.class,
                "userName", String.class,
                "deptId", Long.class,
                "deptName", String.class,
                "checkInDate", String.class,
                "checkInTime", String.class,
                "checkInType", String.class,
                "checkInTypeName", String.class,
                "status", String.class,
                "shiftName", String.class,
                "abnormalMinutes", Integer.class,
                "device", String.class,
                "deviceName", String.class,
                "ipAddress", String.class,
                "actualAddress", String.class,
                "actualLongitude", Double.class,
                "actualLatitude", Double.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class,
                "remark", String.class));
        assertNoColumnOverrides(CheckInRecordPO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(CheckInRecordPO.class);
    }
}