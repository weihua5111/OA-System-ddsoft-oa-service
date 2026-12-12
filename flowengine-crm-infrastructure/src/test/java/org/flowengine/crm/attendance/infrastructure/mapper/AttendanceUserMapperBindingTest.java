package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceUserPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceUserMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceUserMapper 注解 SQL 绑定锁定")
class AttendanceUserMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.AttendanceUserMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, AttendanceUserMapper.class).parse();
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
    @DisplayName("findByUserId：绑定存在，user_id 等值过滤，del_flag='0'，LIMIT 1，返回 PO")
    void findByUserId绑定() {
        MappedStatement ms = ms("findByUserId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceUserPO.class);
        Map<String, Object> params = Map.of("userId", 1L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_user WHERE del_flag = '0' AND user_id = ? LIMIT 1");
        assertThat(paramNames("findByUserId", params)).containsExactly("userId");
    }

    @Test
    @DisplayName("findByUserType：绑定存在，user_type 等值过滤，无 LIMIT，返回 PO 列表")
    void findByUserType绑定() {
        MappedStatement ms = ms("findByUserType");
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceUserPO.class);
        Map<String, Object> params = Map.of("userType", "1");
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_user WHERE del_flag = '0' AND user_type = ?");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByUserType", params)).containsExactly("userType");
    }

    @Test
    @DisplayName("#27 新增：findByLocationId 绑定存在，location_id 等值过滤，无 LIMIT，返回 PO 列表")
    void findByLocationId绑定() {
        MappedStatement ms = ms("findByLocationId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceUserPO.class);
        Map<String, Object> params = Map.of("locationId", 2L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_user WHERE del_flag = '0' AND location_id = ?");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByLocationId", params)).containsExactly("locationId");
    }

    @Test
    @DisplayName("existsByUserId：绑定存在，COUNT(1) > 0 按 user_id 统计，返回 boolean")
    void existsByUserId绑定() {
        MappedStatement ms = ms("existsByUserId");
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(boolean.class);
        Map<String, Object> params = Map.of("userId", 1L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT COUNT(1) > 0 FROM attendance_user WHERE del_flag = '0' AND user_id = ?");
        assertThat(paramNames("existsByUserId", params)).containsExactly("userId");
    }

    @Test
    @DisplayName("existsByUserIdAndLocationId：绑定存在，user_id + location_id 双等值，返回 boolean")
    void existsByUserIdAndLocationId绑定() {
        MappedStatement ms = ms("existsByUserIdAndLocationId");
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(boolean.class);
        Map<String, Object> params = Map.of("userId", 1L, "locationId", 2L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT COUNT(1) > 0 FROM attendance_user WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND location_id = ?");
        assertThat(paramNames("existsByUserIdAndLocationId", params))
                .containsExactly("userId", "locationId");
    }
}