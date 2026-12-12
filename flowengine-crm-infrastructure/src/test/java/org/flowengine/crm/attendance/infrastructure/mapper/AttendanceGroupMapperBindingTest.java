package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceGroupMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>钉死 findByTimeRange 的「参数在比较左侧」写法（#{currentTime} >= start_time），
 * 以及 existsTimeConflict 的 excludeId 双占位与 IS NULL 兜底、返回 boolean 的现状。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceGroupMapper 注解 SQL 绑定锁定")
class AttendanceGroupMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.AttendanceGroupMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, AttendanceGroupMapper.class).parse();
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
    @DisplayName("findByTimeRange：绑定存在，enable='1'，currentTime 在比较左侧，LIMIT 1，返回 PO")
    void findByTimeRange绑定与参数位置() {
        MappedStatement ms = ms("findByTimeRange");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceGroupPO.class);
        Map<String, Object> params = Map.of("currentTime", "09:30:00");
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_group WHERE del_flag = '0'");
        assertThat(sql).contains("AND enable = '1'");
        assertThat(sql).contains("AND ? >= start_time");
        assertThat(sql).contains("AND ? <= end_time");
        assertThat(sql).contains("LIMIT 1");
        assertThat(paramNames("findByTimeRange", params)).containsExactly("currentTime", "currentTime");
    }

    @Test
    @DisplayName("existsTimeConflict：绑定存在，区间相交判定 + excludeId IS NULL 兜底，excludeId 双占位，返回 boolean")
    void existsTimeConflict绑定与排除口径() {
        MappedStatement ms = ms("existsTimeConflict");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(boolean.class);
        Map<String, Object> params = new HashMap<>();
        params.put("startTime", "09:00:00");
        params.put("endTime", "18:00:00");
        params.put("excludeId", null);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT COUNT(1) > 0 FROM attendance_group WHERE del_flag = '0'");
        assertThat(sql).contains("AND ((start_time <= ? AND end_time >= ?)");
        assertThat(sql).contains("AND (? IS NULL OR id != ?))");
        assertThat(paramNames("existsTimeConflict", params))
                .containsExactly("endTime", "startTime", "excludeId", "excludeId");
    }
}