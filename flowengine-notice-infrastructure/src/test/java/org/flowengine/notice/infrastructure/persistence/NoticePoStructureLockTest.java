package org.flowengine.notice.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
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
 * M4 notice 批结构锁定：PO 的表映射与纯化前实体逐字一致，域实体不再携带任何 MyBatis-Plus 注解。
 *
 * <p>本批 4 张表原实体只有 @TableName 一处 MP 注解，无 @TableId/@TableField——
 * PO 侧也不允许凭空多出任何映射注解（多一个注解就多一条生成 SQL 的差异面）。
 */
@DisplayName("NOTICE 批 PO 表映射结构锁定")
@Tag("dev")
class NoticePoStructureLockTest {

    private static final Map<String, String> TABLES = Map.ofEntries(
            Map.entry("FlowEngineSysNotice", "fe_oa_notice"),
            Map.entry("SysNoticeModule", "fe_oa_notice_module"),
            Map.entry("SysNoticeOptions", "fe_oa_notice_options"),
            Map.entry("SysUserChannelConfig", "system_user_config"));

    static Stream<String> names() {
        return TABLES.keySet().stream().sorted();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void PO表名逐字一致且无凭空多出的映射注解(String name) throws Exception {
        Class<?> po = Class.forName("org.flowengine.infrastructure.notice.persistence." + name + "PO");
        TableName tableName = po.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo(TABLES.get(name));
        assertThat(tableName.autoResultMap()).isFalse();

        Field id = po.getDeclaredField("id");
        assertThat(id.getAnnotation(TableId.class))
                .as("本批原实体无 @TableId（主键靠 MP 按属性名 id 推断），PO 不得新增").isNull();
        for (Field f : po.getDeclaredFields()) {
            assertThat(f.getAnnotation(TableField.class))
                    .as("本批原实体无 @TableField，PO 不得凭空多出列映射注解: " + f.getName()).isNull();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void 域实体零MP注解(String name) throws Exception {
        Class<?> dom = Class.forName("org.flowengine.notice.domain.model.entity." + name);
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
