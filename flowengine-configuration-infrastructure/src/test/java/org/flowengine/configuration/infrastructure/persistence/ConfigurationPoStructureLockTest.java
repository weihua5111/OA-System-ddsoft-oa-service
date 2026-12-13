package org.flowengine.configuration.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M4 configuration 批结构锁定：PO 的表映射与纯化前实体逐字一致（@TableId AUTO、四个审计列 fill 策略、
 * @TableLogic、IndexSetting.layoutType→layout_type 列名映射），域实体不再携带任何 MyBatis-Plus 注解。
 */
@DisplayName("CONFIGURATION 批 PO 表映射结构锁定")
@Tag("dev")
class ConfigurationPoStructureLockTest {

    private static final Map<String, String> TABLES = Map.ofEntries(
            Map.entry("AppIcon", "sys_app_icon"),
            Map.entry("CssSetting", "sys_css_setting"),
            Map.entry("IndexSetting", "sys_index_setting"),
            Map.entry("PersonalInformation", "sys_personal_information"),
            Map.entry("SystemConfig", "sys_configuration"));

    static Stream<String> names() {
        return TABLES.keySet().stream().sorted();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void PO表名主键与填充策略逐字一致(String name) throws Exception {
        Class<?> po = Class.forName("org.flowengine.configuration.infrastructure.configuration.persistence." + name + "PO");
        TableName tableName = po.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo(TABLES.get(name));
        assertThat(tableName.autoResultMap()).isFalse();

        Field id = po.getDeclaredField("id");
        assertThat(id.getAnnotation(TableId.class).type()).isEqualTo(IdType.AUTO);

        for (Field f : po.getDeclaredFields()) {
            TableField tf = f.getAnnotation(TableField.class);
            switch (f.getName()) {
                case "createBy", "createTime" ->
                        assertThat(tf.fill()).as("审计列 " + f.getName() + " 的 INSERT 填充策略").isEqualTo(FieldFill.INSERT);
                case "updateBy", "updateTime" ->
                        assertThat(tf.fill()).as("审计列 " + f.getName() + " 的 INSERT_UPDATE 填充策略").isEqualTo(FieldFill.INSERT_UPDATE);
                case "layoutType" -> {
                    assertThat(tf).as("layoutType 必须保留 layout_type 列名映射（PostgreSQL 保留字规避）").isNotNull();
                    assertThat(tf.value()).isEqualTo("layout_type");
                    assertThat(tf.fill()).isEqualTo(FieldFill.DEFAULT);
                }
                default -> assertThat(tf).as("本批原实体其余字段均无 @TableField，PO 不得凭空多出: " + f.getName()).isNull();
            }
        }

        Field delFlag = po.getDeclaredField("delFlag");
        assertThat(delFlag.getAnnotation(TableLogic.class)).isNotNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void 域实体零MP注解(String name) throws Exception {
        Class<?> dom = Class.forName("org.flowengine.configuration.domain.model.configuration.entity." + name);
        assertNoMp(dom.getAnnotations());
        for (Field f : dom.getDeclaredFields()) {
            assertNoMp(f.getAnnotations());
        }
    }

    private static void assertNoMp(Annotation[] annotations) {
        for (Annotation a : annotations) {
            assertThat(a.annotationType().getName()).doesNotStartWith("com.baomidou");
        }
    }
}
