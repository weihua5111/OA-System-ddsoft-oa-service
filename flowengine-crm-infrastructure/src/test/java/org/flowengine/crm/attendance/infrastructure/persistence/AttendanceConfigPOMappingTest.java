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
 * {@link AttendanceConfigPO} 表映射反射锁定（冻结区：只锁现状）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceConfigPO 表映射锁定")
class AttendanceConfigPOMappingTest {

    @Test
    @DisplayName("表名 attendance_config，主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(AttendanceConfigPO.class, "attendance_config");
        assertId(AttendanceConfigPO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：9 字段，列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(AttendanceConfigPO.class, expected(
                "id", Long.class,
                "limitEnabled", String.class,
                "remindMinutes", Integer.class,
                "remindEnabled", String.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class));
        assertNoColumnOverrides(AttendanceConfigPO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(AttendanceConfigPO.class);
    }
}