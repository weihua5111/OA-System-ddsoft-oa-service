package org.flowengine.crm.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SysUserProfilePO} 表映射注解反射锁定。
 *
 * <p>钉死：@TableName 必须是宿主 sys_user、主键 user_id 且 IdType.INPUT、
 * 字段集恰好六个且类型不漂移 —— entryDate 是 LocalDate（提成时间档按日算）、
 * createTime 是 LocalDateTime（入职日期兜底来源）、delFlag 是 String（char(1)）。
 */
@DisplayName("SysUserProfilePO 表映射列集锁定")
@Tag("dev")
@Tag("local")
class SysUserProfilePOTableMappingTest {

    @Test
    @DisplayName("@TableName 锁定 sys_user，主键 user_id + IdType.INPUT")
    void 表名与主键注解() {
        TableName tableName = SysUserProfilePO.class.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo("sys_user");

        TableId tableId = field("userId").getAnnotation(TableId.class);
        assertThat(tableId).isNotNull();
        assertThat(tableId.value()).isEqualTo("user_id");
        assertThat(tableId.type()).isEqualTo(IdType.INPUT);
    }

    @Test
    @DisplayName("字段集恰好六个：userId/nickName/deptId/entryDate/createTime/delFlag，类型不漂移")
    void 字段集与类型() {
        Set<String> fields = Arrays.stream(SysUserProfilePO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName).collect(Collectors.toSet());
        assertThat(fields).containsExactlyInAnyOrder(
                "userId", "nickName", "deptId", "entryDate", "createTime", "delFlag");

        assertThat(field("userId").getType()).isEqualTo(Long.class);
        assertThat(field("nickName").getType()).isEqualTo(String.class);
        assertThat(field("deptId").getType()).isEqualTo(Long.class);
        assertThat(field("entryDate").getType()).isEqualTo(LocalDate.class);
        assertThat(field("createTime").getType()).isEqualTo(LocalDateTime.class);
        assertThat(field("delFlag").getType()).isEqualTo(String.class);
    }

    private static Field field(String name) {
        try {
            return SysUserProfilePO.class.getDeclaredField(name);
        } catch (NoSuchFieldException e) {
            throw new AssertionError("字段不存在: " + name, e);
        }
    }
}