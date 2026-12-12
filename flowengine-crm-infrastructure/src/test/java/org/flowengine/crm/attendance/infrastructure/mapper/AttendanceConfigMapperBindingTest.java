package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceConfigPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceConfigMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>钉死两条 @Select 的 MappedStatement 存在性、表名、del_flag 过滤与 LIMIT 1，
 * 以及 getLimitEnabled 只取 limit_enabled 单列、返回 String 的现状。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceConfigMapper 注解 SQL 绑定锁定")
class AttendanceConfigMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.AttendanceConfigMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, AttendanceConfigMapper.class).parse();
    }

    private static MappedStatement ms(String method) {
        assertThat(configuration.hasStatement(NS + method))
                .as("MappedStatement 应已注册: " + method).isTrue();
        return configuration.getMappedStatement(NS + method);
    }

    @Test
    @DisplayName("findConfig：绑定存在，SELECT * 取 attendance_config，del_flag='0' 且 LIMIT 1，返回 PO")
    void findConfig绑定与SQL口径() {
        MappedStatement ms = ms("findConfig");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceConfigPO.class);
        String sql = ms.getBoundSql(new HashMap<>()).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_config WHERE del_flag = '0' LIMIT 1");
        assertThat(ms.getBoundSql(new HashMap<>()).getParameterMappings()).isEmpty();
    }

    @Test
    @DisplayName("getLimitEnabled：绑定存在，只取 limit_enabled 单列，del_flag='0' 且 LIMIT 1，返回 String")
    void getLimitEnabled绑定与单列口径() {
        MappedStatement ms = ms("getLimitEnabled");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(String.class);
        String sql = ms.getBoundSql(new HashMap<>()).getSql();
        assertThat(sql).contains("SELECT limit_enabled FROM attendance_config WHERE del_flag = '0' LIMIT 1");
        assertThat(ms.getBoundSql(new HashMap<>()).getParameterMappings()).isEmpty();
    }
}