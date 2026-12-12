package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.apache.ibatis.type.UnknownTypeHandler;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import org.flowengine.crm.infrastructure.persistence.CrmPoStructureExpectations.PoSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 43 个 CRM PO 的持久化结构锁定（防列集静默漂移）。
 *
 * <p>逐 PO 断言：@TableName 表名与 autoResultMap 现状、声明字段集（名称+类型，含顺序无关全集比对）、
 * 主键 @TableId(ASSIGN_ID)、每个字段的 @TableField 列名 / 填充策略 / jsonb 类型处理器 /
 * updateStrategy / exist 现状；无注解字段同时锁「注解不存在」。
 * 全部 943 个持久化字段逐一覆盖，基线见 {@link CrmPoStructureExpectations}。
 *
 * <p>纯反射断言，不连数据库、不起 Spring 上下文。
 */
@DisplayName("CRM 43 PO 表映射结构现状锁定")
@Tag("dev")
@Tag("local")
class CrmPoStructureLockTest {

    static Stream<PoSpec> specs() {
        return CrmPoStructureExpectations.all();
    }

    private static Class<?> poClass(PoSpec spec) {
        try {
            return Class.forName("org.flowengine.crm.infrastructure.persistence." + spec.className());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 解析 "name:Type|flag1;flag2" 规格。 */
    private static Map<String, Map<String, String>> parseFields(PoSpec spec) {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        for (String s : spec.fieldSpecs()) {
            String[] head = s.split("\\|", 2);
            String[] nt = head[0].split(":", 2);
            Map<String, String> flags = new LinkedHashMap<>();
            flags.put("type", nt[1]);
            if (head.length > 1) {
                for (String flag : head[1].split(";")) {
                    int eq = flag.indexOf('=');
                    if (eq < 0) {
                        flags.put(flag, "");
                    } else {
                        flags.put(flag.substring(0, eq), flag.substring(eq + 1));
                    }
                }
            }
            out.put(nt[0], flags);
        }
        return out;
    }

    private static Map<String, Field> declaredInstanceFields(Class<?> c) {
        Map<String, Field> out = new LinkedHashMap<>();
        for (Field f : c.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                out.put(f.getName(), f);
            }
        }
        return out;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("specs")
    @DisplayName("表名与字段集：@TableName 现状一致，字段名+类型全集与基线零差分")
    void 表名与字段集锁定(PoSpec spec) {
        Class<?> c = poClass(spec);

        TableName tableName = c.getAnnotation(TableName.class);
        assertThat(tableName).as("%s 必须标注 @TableName", spec).isNotNull();
        assertThat(tableName.value()).as("%s 表名", spec).isEqualTo(spec.table());
        // #14：全部 PO 开启 autoResultMap=true，jsonb typeHandler 读写对称（查询结果映射也走声明的 handler）
        assertThat(tableName.autoResultMap()).as("%s autoResultMap 应开启", spec).isTrue();

        Map<String, Field> actual = declaredInstanceFields(c);
        Map<String, Map<String, String>> expected = parseFields(spec);

        assertThat(actual.keySet()).as("%s 字段名集（增删字段即红）", spec)
                .containsExactlyInAnyOrderElementsOf(expected.keySet());

        List<String> actualPairs = new ArrayList<>();
        actual.forEach((name, f) -> actualPairs.add(name + ":" + f.getType().getSimpleName()));
        List<String> expectedPairs = new ArrayList<>();
        expected.forEach((name, flags) -> expectedPairs.add(name + ":" + flags.get("type")));
        assertThat(actualPairs).as("%s 字段名+类型集（改类型即红）", spec)
                .containsExactlyInAnyOrderElementsOf(expectedPairs);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("specs")
    @DisplayName("主键与填充策略：唯一 @TableId(ASSIGN_ID)，逐字段 fill 现状一致，无 @TableLogic")
    void 主键与填充策略锁定(PoSpec spec) {
        Class<?> c = poClass(spec);
        Map<String, Field> actual = declaredInstanceFields(c);
        Map<String, Map<String, String>> expected = parseFields(spec);

        List<String> idFields = new ArrayList<>();
        for (Map.Entry<String, Field> e : actual.entrySet()) {
            Field f = e.getValue();
            Map<String, String> flags = expected.get(e.getKey());

            TableId tableId = f.getAnnotation(TableId.class);
            if (flags.containsKey("id")) {
                idFields.add(e.getKey());
                assertThat(tableId).as("%s.%s 应有 @TableId", spec, e.getKey()).isNotNull();
                assertThat(tableId.type()).as("%s.%s 主键策略", spec, e.getKey()).isEqualTo(IdType.ASSIGN_ID);
                assertThat(tableId.value()).as("%s.%s 主键列名现状（默认空走字段名）", spec, e.getKey()).isEmpty();
            } else {
                assertThat(tableId).as("%s.%s 不应有 @TableId", spec, e.getKey()).isNull();
            }

            assertThat(f.getAnnotation(TableLogic.class)).as("%s.%s 现状无 @TableLogic", spec, e.getKey()).isNull();

            TableField tf = f.getAnnotation(TableField.class);
            FieldFill expectedFill = flags.containsKey("fill") ? FieldFill.valueOf(flags.get("fill")) : FieldFill.DEFAULT;
            FieldFill actualFill = tf == null ? FieldFill.DEFAULT : tf.fill();
            assertThat(actualFill).as("%s.%s 填充策略", spec, e.getKey()).isEqualTo(expectedFill);
        }
        assertThat(idFields).as("%s 有且仅有一个 @TableId 字段", spec).containsExactly("id");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("specs")
    @DisplayName("列名与类型处理器：逐字段 @TableField 列名/jsonb handler/updateStrategy/exist 现状一致")
    void 列名与类型处理器锁定(PoSpec spec) {
        Class<?> c = poClass(spec);
        Map<String, Field> actual = declaredInstanceFields(c);
        Map<String, Map<String, String>> expected = parseFields(spec);

        for (Map.Entry<String, Map<String, String>> e : expected.entrySet()) {
            String name = e.getKey();
            Map<String, String> flags = e.getValue();
            Field f = actual.get(name);
            assertThat(f).as("%s.%s 字段存在", spec, name).isNotNull();

            TableField tf = f.getAnnotation(TableField.class);
            boolean annotated = flags.containsKey("col") || flags.containsKey("th")
                    || flags.containsKey("us") || flags.containsKey("fill");
            if (!annotated) {
                // 锁「注解不存在」：静默加 @TableField（改列名/exist=false/策略）必须显式过基线评审
                assertThat(tf).as("%s.%s 现状无 @TableField，新增须更新基线", spec, name).isNull();
                continue;
            }
            assertThat(tf).as("%s.%s 应有 @TableField", spec, name).isNotNull();
            assertThat(tf.value()).as("%s.%s 显式列名", spec, name).isEqualTo(flags.getOrDefault("col", ""));
            assertThat(tf.exist()).as("%s.%s exist 现状", spec, name).isTrue();
            assertThat(tf.typeHandler())
                    .as("%s.%s 类型处理器", spec, name)
                    // 本仓 MyBatis-Plus 版本 @TableField 的 typeHandler 默认值是 UnknownTypeHandler
                    .isEqualTo(flags.containsKey("th") ? JsonbTypeHandler.class : UnknownTypeHandler.class);
            assertThat(tf.updateStrategy())
                    .as("%s.%s 更新策略", spec, name)
                    .isEqualTo(flags.containsKey("us") ? FieldStrategy.valueOf(flags.get("us")) : FieldStrategy.DEFAULT);
        }
    }
}