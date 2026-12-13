package org.flowengine.monitor.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * M4 monitor 批结构锁定：5 个聚合根全部剥离 MyBatis-Plus 注解；
 * 唯一挂 BaseMapper 的 MonitorWebSocketLog 由 infra 侧 PO 逐字承接
 * （@TableId AUTO + create/updateTime fill），其余 4 个聚合本批无 mapper 挂钩，
 * 原注解即死配置，剥离即为零行为变更，PO 也不允许为其凭空出现。
 */
@DisplayName("MONITOR 批聚合根零 MP 注解与 PO 表映射结构锁定")
@Tag("dev")
class MonitorPoStructureLockTest {

    static Stream<String> aggregates() {
        return Stream.of("MonitorAlert", "MonitorAlertHistory", "MonitorLog",
                "MonitorOnlineUser", "MonitorWebSocketLog");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("aggregates")
    void 聚合根零MP注解(String name) throws Exception {
        Class<?> dom = Class.forName("org.flowengine.monitor.domain.model.aggregate." + name);
        assertNoMp(dom.getAnnotations());
        for (Field f : dom.getDeclaredFields()) {
            assertNoMp(f.getAnnotations());
        }
    }

    @Test
    void PO表名主键与填充策略逐字一致() throws Exception {
        Class<?> po = Class.forName("org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO");
        TableName tableName = po.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo("sys_websocket_connection_log");
        assertThat(tableName.autoResultMap()).isFalse();

        Field id = po.getDeclaredField("id");
        assertThat(id.getAnnotation(TableId.class).type()).isEqualTo(IdType.AUTO);

        assertThat(po.getDeclaredField("createTime").getAnnotation(TableField.class).fill())
                .isEqualTo(FieldFill.INSERT);
        assertThat(po.getDeclaredField("updateTime").getAnnotation(TableField.class).fill())
                .isEqualTo(FieldFill.INSERT_UPDATE);
        for (Field f : po.getDeclaredFields()) {
            if (!f.getName().equals("createTime") && !f.getName().equals("updateTime")) {
                assertThat(f.getAnnotation(TableField.class))
                        .as("原实体除两个审计列外无 @TableField，PO 不得凭空多出: " + f.getName()).isNull();
            }
        }
        assertThatThrownBy(() -> po.getDeclaredField("delFlag"))
                .as("原实体无 delFlag 列（清理走物理 DELETE），PO 不得新增")
                .isInstanceOf(NoSuchFieldException.class);
    }

    private static void assertNoMp(Annotation[] annotations) {
        for (Annotation a : annotations) {
            assertThat(a.annotationType().getName()).doesNotStartWith("com.baomidou");
        }
    }
}
