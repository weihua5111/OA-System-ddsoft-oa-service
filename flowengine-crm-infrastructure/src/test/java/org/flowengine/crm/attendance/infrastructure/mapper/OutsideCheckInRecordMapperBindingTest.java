package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.OutsideCheckInRecordPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link OutsideCheckInRecordMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>注意表名是 attendance_outside_checkin（不带 _record 后缀），与 PO 类名不同形，逐字锁住。
 */
@Tag("dev")
@Tag("local")
@DisplayName("OutsideCheckInRecordMapper 注解 SQL 绑定锁定")
class OutsideCheckInRecordMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.OutsideCheckInRecordMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, OutsideCheckInRecordMapper.class).parse();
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
    @DisplayName("findByUserId：绑定存在，表名 attendance_outside_checkin，user_id 等值，无排序无 LIMIT")
    void findByUserId绑定与表名() {
        MappedStatement ms = ms("findByUserId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(OutsideCheckInRecordPO.class);
        Map<String, Object> params = Map.of("userId", 1L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_outside_checkin WHERE del_flag = '0' AND user_id = ?");
        assertThat(sql).doesNotContain("ORDER BY");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByUserId", params)).containsExactly("userId");
    }

    @Test
    @DisplayName("findByUserIdAndDateRange：绑定存在，check_date BETWEEN 闭区间，按日期+时间升序")
    void findByUserIdAndDateRange绑定() {
        Map<String, Object> params = Map.of("userId", 1L, "startDate", "2026-12-01", "endDate", "2026-12-31");
        String sql = ms("findByUserIdAndDateRange").getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_outside_checkin WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND check_date BETWEEN ? AND ?");
        assertThat(sql).contains("ORDER BY check_date ASC, check_time ASC");
        assertThat(paramNames("findByUserIdAndDateRange", params))
                .containsExactly("userId", "startDate", "endDate");
        assertThat(ms("findByUserIdAndDateRange").getResultMaps().get(0).getType())
                .isEqualTo(OutsideCheckInRecordPO.class);
    }
}