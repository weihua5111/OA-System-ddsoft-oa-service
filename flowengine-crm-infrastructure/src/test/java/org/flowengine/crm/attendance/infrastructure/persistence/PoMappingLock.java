package org.flowengine.crm.attendance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 考勤 PO 映射锁定的共享断言（仅测试用，不进生产源码）。
 *
 * <p>冻结区口径：只锁现状注解与字段集，任何「看起来该修」的问题只报不修。
 * 列名走 MyBatis-Plus 默认驼峰转下划线，这里同时锁住「没有显式列名覆盖」，
 * 防止有人悄悄加 @TableField(value=...) 改变列映射。
 */
public final class PoMappingLock {

    private PoMappingLock() {
    }

    /** 构造期望字段表（名 / 类型成对传入） */
    public static Map<String, Class<?>> expected(Object... nameTypePairs) {
        assertThat(nameTypePairs.length % 2).isZero();
        Map<String, Class<?>> map = new LinkedHashMap<>();
        for (int i = 0; i < nameTypePairs.length; i += 2) {
            map.put((String) nameTypePairs[i], (Class<?>) nameTypePairs[i + 1]);
        }
        return map;
    }

    /** 锁定 @TableName 表名 */
    public static void assertTable(Class<?> po, String table) {
        TableName tableName = po.getAnnotation(TableName.class);
        assertThat(tableName).as(po.getSimpleName() + " 应有 @TableName").isNotNull();
        assertThat(tableName.value()).isEqualTo(table);
    }

    /** 锁定主键字段：id / Long / @TableId 策略与显式列名 */
    public static void assertId(Class<?> po, IdType idType, String idColumn) throws Exception {
        Field id = po.getDeclaredField("id");
        assertThat(id.getType()).isEqualTo(Long.class);
        TableId tableId = id.getAnnotation(TableId.class);
        assertThat(tableId).as("id 应有 @TableId").isNotNull();
        assertThat(tableId.type()).isEqualTo(idType);
        assertThat(tableId.value()).isEqualTo(idColumn);
        assertThat(id.getAnnotation(TableField.class)).as("id 不应有 @TableField").isNull();
    }

    /** 锁定声明字段全集（名 → 类型），多一个少一个都失败 */
    public static void assertFieldSet(Class<?> po, Map<String, Class<?>> expectedFields) {
        Map<String, Class<?>> actual = new LinkedHashMap<>();
        for (Field field : po.getDeclaredFields()) {
            if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            actual.put(field.getName(), field.getType());
        }
        assertThat(actual).isEqualTo(expectedFields);
    }

    /** 锁定所有字段都没有显式列名覆盖（列名 = 驼峰转下划线的隐式映射） */
    public static void assertNoColumnOverrides(Class<?> po) {
        for (Field field : po.getDeclaredFields()) {
            if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            TableField tableField = field.getAnnotation(TableField.class);
            if (tableField != null) {
                assertThat(tableField.value())
                        .as(po.getSimpleName() + "." + field.getName() + " 不应显式指定列名").isEmpty();
                assertThat(tableField.exist())
                        .as(po.getSimpleName() + "." + field.getName() + " 应为真实列").isTrue();
            }
        }
    }

    /** 锁定审计填充与逻辑删除：createTime INSERT 填充 / updateTime INSERT_UPDATE 填充 / delFlag @TableLogic */
    public static void assertAuditFillAndLogic(Class<?> po) throws Exception {
        Field createTime = po.getDeclaredField("createTime");
        assertThat(createTime.getType()).isEqualTo(LocalDateTime.class);
        TableField createFill = createTime.getAnnotation(TableField.class);
        assertThat(createFill).as("createTime 应有 @TableField(fill)").isNotNull();
        assertThat(createFill.fill()).isEqualTo(FieldFill.INSERT);

        Field updateTime = po.getDeclaredField("updateTime");
        assertThat(updateTime.getType()).isEqualTo(LocalDateTime.class);
        TableField updateFill = updateTime.getAnnotation(TableField.class);
        assertThat(updateFill).as("updateTime 应有 @TableField(fill)").isNotNull();
        assertThat(updateFill.fill()).isEqualTo(FieldFill.INSERT_UPDATE);

        Field delFlag = po.getDeclaredField("delFlag");
        assertThat(delFlag.getType()).isEqualTo(String.class);
        assertThat(delFlag.getAnnotation(TableLogic.class)).as("delFlag 应有 @TableLogic").isNotNull();

        // createBy / updateBy 是普通列，不参与自动填充
        for (String name : new String[] {"createBy", "updateBy"}) {
            Field field = po.getDeclaredField(name);
            assertThat(field.getType()).isEqualTo(String.class);
            TableField tableField = field.getAnnotation(TableField.class);
            if (tableField != null) {
                assertThat(tableField.fill()).isEqualTo(FieldFill.DEFAULT);
            }
        }
    }
}