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
 * {@link AttendanceLocationPO} 表映射反射锁定（冻结区：只锁现状）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceLocationPO 表映射锁定")
class AttendanceLocationPOMappingTest {

    @Test
    @DisplayName("表名 attendance_location，主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(AttendanceLocationPO.class, "attendance_location");
        assertId(AttendanceLocationPO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：13 字段（locName 而非 locationName，经纬度 Double），列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(AttendanceLocationPO.class, expected(
                "id", Long.class,
                "locName", String.class,
                "address", String.class,
                "longitude", Double.class,
                "latitude", Double.class,
                "checkRadius", Integer.class,
                "allowOutside", String.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class,
                "remark", String.class));
        assertNoColumnOverrides(AttendanceLocationPO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(AttendanceLocationPO.class);
    }
}