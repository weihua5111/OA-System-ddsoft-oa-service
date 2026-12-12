package org.flowengine.crm.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SysDeptProfilePO} 表映射注解反射锁定。
 *
 * <p>钉死：@TableName 必须是宿主 sys_dept（不是 CRM 自建表）、
 * 主键 dept_id 且 IdType.INPUT（宿主表主键不由 CRM 生成）、
 * 字段集恰好四个（deptId/deptName/leader/delFlag）且类型不漂移 ——
 * leader 是 Long（存 user_id），delFlag 是 String（char(1)）。
 * 多一列少一列都会让只读映射与宿主表对不上。
 */
@DisplayName("SysDeptProfilePO 表映射列集锁定")
@Tag("dev")
@Tag("local")
class SysDeptProfilePOTableMappingTest {

    @Test
    @DisplayName("@TableName 锁定 sys_dept，主键 dept_id + IdType.INPUT")
    void 表名与主键注解() {
        TableName tableName = SysDeptProfilePO.class.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo("sys_dept");

        TableId tableId = field("deptId").getAnnotation(TableId.class);
        assertThat(tableId).isNotNull();
        assertThat(tableId.value()).isEqualTo("dept_id");
        assertThat(tableId.type()).isEqualTo(IdType.INPUT);
    }

    @Test
    @DisplayName("字段集恰好四个：deptId/deptName/leader/delFlag，类型不漂移")
    void 字段集与类型() {
        Set<String> fields = Arrays.stream(SysDeptProfilePO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName).collect(Collectors.toSet());
        assertThat(fields).containsExactlyInAnyOrder("deptId", "deptName", "leader", "delFlag");

        assertThat(field("deptId").getType()).isEqualTo(Long.class);
        assertThat(field("deptName").getType()).isEqualTo(String.class);
        // leader 存的是 user_id，必须是 Long 而不是字符串
        assertThat(field("leader").getType()).isEqualTo(Long.class);
        // 宿主 sys_dept.del_flag 是 char(1)，String 承接
        assertThat(field("delFlag").getType()).isEqualTo(String.class);
    }

    private static Field field(String name) {
        try {
            return SysDeptProfilePO.class.getDeclaredField(name);
        } catch (NoSuchFieldException e) {
            throw new AssertionError("字段不存在: " + name, e);
        }
    }
}