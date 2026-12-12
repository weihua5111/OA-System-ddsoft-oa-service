package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupUserPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceGroupUserMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceGroupUserMapper 注解 SQL 绑定锁定")
class AttendanceGroupUserMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.AttendanceGroupUserMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, AttendanceGroupUserMapper.class).parse();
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
    @DisplayName("findByUuid：绑定存在，按 uuid 等值过滤，del_flag='0'，无 LIMIT，返回 PO 列表")
    void findByUuid绑定() {
        MappedStatement ms = ms("findByUuid");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceGroupUserPO.class);
        Map<String, Object> params = Map.of("uuid", "g-001");
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_group_user WHERE del_flag = '0' AND uuid = ?");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByUuid", params)).containsExactly("uuid");
    }

    @Test
    @DisplayName("#27 新增：findByUserId 绑定存在，按 user_id 等值过滤，del_flag='0'，无 LIMIT，返回 PO 列表")
    void findByUserId绑定() {
        MappedStatement ms = ms("findByUserId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceGroupUserPO.class);
        Map<String, Object> params = Map.of("userId", 7L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_group_user WHERE del_flag = '0' AND user_id = ?");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByUserId", params)).containsExactly("userId");
    }

    @Test
    @DisplayName("existsByUserId：绑定存在，COUNT(1) > 0 按 user_id 统计，返回 boolean")
    void existsByUserId绑定() {
        MappedStatement ms = ms("existsByUserId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(boolean.class);
        Map<String, Object> params = Map.of("userId", 1L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT COUNT(1) > 0 FROM attendance_group_user WHERE del_flag = '0' AND user_id = ?");
        assertThat(paramNames("existsByUserId", params)).containsExactly("userId");
    }
}