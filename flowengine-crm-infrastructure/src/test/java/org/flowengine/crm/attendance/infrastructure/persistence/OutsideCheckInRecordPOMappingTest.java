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
 * {@link OutsideCheckInRecordPO} 表映射反射锁定（冻结区：只锁现状）。
 *
 * <p>attachments 是 String 列（JSON 文本），不是类型处理器映射的 List ——
 * JSON 解析口径在仓储实现里，这里锁住「列就是裸字符串」的现状。
 */
@Tag("dev")
@Tag("local")
@DisplayName("OutsideCheckInRecordPO 表映射锁定")
class OutsideCheckInRecordPOMappingTest {

    @Test
    @DisplayName("表名 attendance_outside_checkin（无 _record 后缀），主键 id 为 AUTO 自增")
    void 表名与主键策略() throws Exception {
        assertTable(OutsideCheckInRecordPO.class, "attendance_outside_checkin");
        assertId(OutsideCheckInRecordPO.class, IdType.AUTO, "");
    }

    @Test
    @DisplayName("字段全集锁定：20 字段，attachments 为裸 String JSON 列，列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        assertFieldSet(OutsideCheckInRecordPO.class, expected(
                "id", Long.class,
                "userId", Long.class,
                "userName", String.class,
                "deptId", Long.class,
                "deptName", String.class,
                "checkType", String.class,
                "checkTypeName", String.class,
                "checkDate", String.class,
                "checkTime", String.class,
                "locationName", String.class,
                "address", String.class,
                "longitude", Double.class,
                "latitude", Double.class,
                "remark", String.class,
                "attachments", String.class,
                "createBy", String.class,
                "createTime", LocalDateTime.class,
                "updateBy", String.class,
                "updateTime", LocalDateTime.class,
                "delFlag", String.class));
        assertNoColumnOverrides(OutsideCheckInRecordPO.class);
    }

    @Test
    @DisplayName("审计填充与逻辑删除：createTime INSERT / updateTime INSERT_UPDATE / delFlag @TableLogic")
    void 审计填充与逻辑删除() throws Exception {
        assertAuditFillAndLogic(OutsideCheckInRecordPO.class);
    }
}