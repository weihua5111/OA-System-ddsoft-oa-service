package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceDailySummaryPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link AttendanceDailySummaryMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>重点钉死 findByDateRangeForStatistics 的 SELECT * 口径：
 * attendance_daily_summary 的 absent 列是 jsqlparser 5.2 保留字，
 * SQL 文本一旦出现显式 absent 列名，租户拦截器解析即失败（接口 500）。
 * 同时锁 COALESCE/CAST 兜底写法与参数顺序。
 */
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceDailySummaryMapper 注解 SQL 绑定锁定")
class AttendanceDailySummaryMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.AttendanceDailySummaryMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, AttendanceDailySummaryMapper.class).parse();
    }

    private static MappedStatement ms(String method) {
        assertThat(configuration.hasStatement(NS + method))
                .as("MappedStatement 应已注册: " + method).isTrue();
        return configuration.getMappedStatement(NS + method);
    }

    private static String sqlOf(String method, Map<String, Object> params) {
        return ms(method).getBoundSql(params).getSql();
    }

    private static List<String> paramNames(String method, Map<String, Object> params) {
        return ms(method).getBoundSql(params).getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList();
    }

    @Test
    @DisplayName("findByUserIdAndDate：绑定存在，user_id + check_date 等值过滤，LIMIT 1，返回 PO")
    void findByUserIdAndDate绑定() {
        MappedStatement ms = ms("findByUserIdAndDate");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceDailySummaryPO.class);
        Map<String, Object> params = Map.of("userId", 1L, "checkDate", "2026-12-01");
        String sql = sqlOf("findByUserIdAndDate", params);
        assertThat(sql).contains("SELECT * FROM attendance_daily_summary WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND check_date = ? LIMIT 1");
        assertThat(paramNames("findByUserIdAndDate", params)).containsExactly("userId", "checkDate");
    }

    @Test
    @DisplayName("findByUserIdAndDateRange：绑定存在，BETWEEN 闭区间，按 check_date 升序，无 LIMIT")
    void findByUserIdAndDateRange绑定() {
        Map<String, Object> params = Map.of("userId", 1L, "startDate", "2026-12-01", "endDate", "2026-12-31");
        String sql = sqlOf("findByUserIdAndDateRange", params);
        assertThat(sql).contains("SELECT * FROM attendance_daily_summary WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND check_date BETWEEN ? AND ?");
        assertThat(sql).contains("ORDER BY check_date ASC");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByUserIdAndDateRange", params))
                .containsExactly("userId", "startDate", "endDate");
        assertThat(ms("findByUserIdAndDateRange").getResultMaps().get(0).getType())
                .isEqualTo(AttendanceDailySummaryPO.class);
    }

    @Test
    @DisplayName("findByDeptIdAndDateRange：绑定存在，INNER JOIN sys_user 双 del_flag 过滤，按 check_date 升序")
    void findByDeptIdAndDateRange绑定() {
        Map<String, Object> params = Map.of("deptId", 9L, "startDate", "2026-12-01", "endDate", "2026-12-31");
        String sql = sqlOf("findByDeptIdAndDateRange", params);
        assertThat(sql).contains("SELECT ads.* FROM attendance_daily_summary ads");
        assertThat(sql).contains("INNER JOIN sys_user u ON ads.user_id = u.user_id");
        assertThat(sql).contains("WHERE ads.del_flag = '0' AND u.del_flag = '0'");
        assertThat(sql).contains("AND u.dept_id = ?");
        assertThat(sql).contains("AND ads.check_date BETWEEN ? AND ?");
        assertThat(sql).contains("ORDER BY ads.check_date ASC");
        assertThat(paramNames("findByDeptIdAndDateRange", params))
                .containsExactly("deptId", "startDate", "endDate");
    }

    @Test
    @DisplayName("findByDateRangeForStatistics：必须保持 SELECT *（absent 是 jsqlparser 保留字，显式列清单会 500）")
    void statistics必须SelectStar不含absent列名() {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", null);
        params.put("startDate", null);
        params.put("endDate", null);
        params.put("limit", 100);
        String sql = sqlOf("findByDateRangeForStatistics", params);
        assertThat(sql).startsWith("SELECT * FROM attendance_daily_summary");
        assertThat(sql).doesNotContain("absent");
    }

    @Test
    @DisplayName("findByDateRangeForStatistics：COALESCE/CAST 兜底写法、人员优先排序与 LIMIT 参数逐字锁定")
    void statistics兜底写法与参数顺序() {
        Map<String, Object> params = Map.of("userId", 1L, "startDate", "2026-12-01",
                "endDate", "2026-12-31", "limit", 500);
        String sql = sqlOf("findByDateRangeForStatistics", params);
        assertThat(sql).contains("WHERE del_flag = '0'");
        assertThat(sql).contains("AND check_date >= COALESCE(CAST(? AS varchar), check_date)");
        assertThat(sql).contains("AND check_date <= COALESCE(CAST(? AS varchar), check_date)");
        assertThat(sql).contains("AND user_id = COALESCE(?, user_id)");
        assertThat(sql).contains("ORDER BY user_id ASC, check_date ASC");
        assertThat(sql).contains("LIMIT ?");
        assertThat(paramNames("findByDateRangeForStatistics", params))
                .containsExactly("startDate", "endDate", "userId", "limit");
        assertThat(ms("findByDateRangeForStatistics").getResultMaps().get(0).getType())
                .isEqualTo(AttendanceDailySummaryPO.class);
    }
}