package org.flowengine.crm.infrastructure.attendance.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import org.flowengine.crm.attendance.infrastructure.persistence.PoMappingLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceCheckinProfilePO} 表映射反射锁定（冻结区：只锁现状）。
 *
 * <p>这是 CRM 域对宿主 attendance_checkin_record 表的只读投影：
 * 主键是 INPUT（读宿主已有 id，不生成）、只保留统计需要的 7 列、
 * 没有审计填充、delFlag 没有 @TableLogic（过滤由调用方条件构造器负责）——
 * 这些现状全部逐字锁住，改动需先过裁决。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceCheckinProfilePO 只读投影映射锁定")
class AttendanceCheckinProfilePOMappingTest {

    @Test
    @DisplayName("表名 attendance_checkin_record，主键 id 为 INPUT 且显式列名 id（读宿主数据不生成主键）")
    void 表名与INPUT主键() throws Exception {
        PoMappingLock.assertTable(AttendanceCheckinProfilePO.class, "attendance_checkin_record");
        PoMappingLock.assertId(AttendanceCheckinProfilePO.class, IdType.INPUT, "id");
    }

    @Test
    @DisplayName("字段全集锁定：只保留统计需要的 7 列，列名全部走隐式驼峰转下划线")
    void 字段全集与隐式列名() {
        PoMappingLock.assertFieldSet(AttendanceCheckinProfilePO.class, PoMappingLock.expected(
                "id", Long.class,
                "userId", Long.class,
                "checkInDate", String.class,
                "checkInTime", String.class,
                "checkInType", String.class,
                "status", String.class,
                "delFlag", String.class));
        PoMappingLock.assertNoColumnOverrides(AttendanceCheckinProfilePO.class);
    }

    @Test
    @DisplayName("现状 quirk 锁定：无自动填充注解、delFlag 无 @TableLogic（逻辑删除过滤交给调用方）")
    void 无填充与无TableLogic() {
        for (Field field : AttendanceCheckinProfilePO.class.getDeclaredFields()) {
            if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            TableField tableField = field.getAnnotation(TableField.class);
            if (tableField != null) {
                assertThat(tableField.fill())
                        .as(field.getName() + " 不应有自动填充").isEqualTo(com.baomidou.mybatisplus.annotation.FieldFill.DEFAULT);
            }
            assertThat(field.getAnnotation(TableLogic.class))
                    .as(field.getName() + " 不应有 @TableLogic").isNull();
        }
    }
}