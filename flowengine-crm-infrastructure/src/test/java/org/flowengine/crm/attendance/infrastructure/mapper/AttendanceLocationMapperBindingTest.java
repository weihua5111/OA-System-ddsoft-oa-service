package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceLocationPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceLocationMapper} 注解 SQL 绑定锁定（#28 修复新增）。
 *
 * <p>取证结论：attendance_location 无用户归属列，用户-地点关系在
 * attendance_user.location_id；findByUserId 经该表 JOIN 过滤，
 * ORDER BY l.id ASC LIMIT 1 保证多归属时取数确定。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceLocationMapper 注解 SQL 绑定锁定")
class AttendanceLocationMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.AttendanceLocationMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, AttendanceLocationMapper.class).parse();
    }

    private static MappedStatement ms(String method) {
        assertThat(configuration.hasStatement(NS + method))
                .as("MappedStatement 应已注册: " + method).isTrue();
        return configuration.getMappedStatement(NS + method);
    }

    private static List<String> paramNames(String method, Map<String, Object> params) {
        return ms(method).getBoundSql(params).getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList();
    }

    @Test
    @DisplayName("findByUserId：经 attendance_user 关联过滤 user_id，双 del_flag='0'，ORDER BY l.id ASC LIMIT 1")
    void findByUserId绑定() {
        MappedStatement ms = ms("findByUserId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceLocationPO.class);
        Map<String, Object> params = Map.of("userId", 7L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT l.* FROM attendance_location l");
        assertThat(sql).contains("JOIN attendance_user u ON u.location_id = l.id AND u.del_flag = '0'");
        assertThat(sql).contains("WHERE l.del_flag = '0' AND u.user_id = ?");
        assertThat(sql).contains("ORDER BY l.id ASC LIMIT 1");
        assertThat(paramNames("findByUserId", params)).containsExactly("userId");
    }
}