package org.flowengine.crm.attendance.infrastructure.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.attendance.infrastructure.persistence.CheckInRecordPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CheckInRecordMapper} 注解 SQL 绑定锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>现状 quirks 一并锁住：findTodayCheckIn / findTodayCheckInByType 是 LIMIT 1 但无 ORDER BY
 * （同一天多条时取哪条由存储顺序决定）；findByUserIdAndDate 无 LIMIT。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CheckInRecordMapper 注解 SQL 绑定锁定")
class CheckInRecordMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.attendance.infrastructure.mapper.CheckInRecordMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, CheckInRecordMapper.class).parse();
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
    @DisplayName("findByUserIdAndDate：绑定存在，check_in_date 等值过滤，无 LIMIT 无排序，返回 PO 列表")
    void findByUserIdAndDate绑定() {
        MappedStatement ms = ms("findByUserIdAndDate");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(CheckInRecordPO.class);
        Map<String, Object> params = Map.of("userId", 1L, "checkDate", "2026-12-01");
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_checkin_record WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND check_in_date = ?");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(sql).doesNotContain("ORDER BY");
        assertThat(paramNames("findByUserIdAndDate", params)).containsExactly("userId", "checkDate");
    }

    @Test
    @DisplayName("findTodayCheckIn：绑定存在，LIMIT 1 但无 ORDER BY（现状 quirk：取哪条由存储顺序决定）")
    void findTodayCheckIn绑定与无排序quirk() {
        Map<String, Object> params = Map.of("userId", 1L, "checkDate", "2026-12-01");
        String sql = ms("findTodayCheckIn").getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_checkin_record WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND check_in_date = ? LIMIT 1");
        assertThat(sql).doesNotContain("ORDER BY");
        assertThat(ms("findTodayCheckIn").getResultMaps().get(0).getType()).isEqualTo(CheckInRecordPO.class);
    }

    @Test
    @DisplayName("findTodayCheckInByType：绑定存在，追加 check_in_type 等值，LIMIT 1 无 ORDER BY")
    void findTodayCheckInByType绑定() {
        Map<String, Object> params = Map.of("userId", 1L, "checkDate", "2026-12-01", "checkInType", "1");
        String sql = ms("findTodayCheckInByType").getBoundSql(params).getSql();
        assertThat(sql).contains("AND user_id = ? AND check_in_date = ?");
        assertThat(sql).contains("AND check_in_type = ? LIMIT 1");
        assertThat(sql).doesNotContain("ORDER BY");
        assertThat(paramNames("findTodayCheckInByType", params))
                .containsExactly("userId", "checkDate", "checkInType");
    }

    @Test
    @DisplayName("findByUserIdAndDateRange：绑定存在，BETWEEN 闭区间，按日期+时间升序")
    void findByUserIdAndDateRange绑定() {
        Map<String, Object> params = Map.of("userId", 1L, "startDate", "2026-12-01", "endDate", "2026-12-31");
        String sql = ms("findByUserIdAndDateRange").getBoundSql(params).getSql();
        assertThat(sql).contains("AND user_id = ? AND check_in_date BETWEEN ? AND ?");
        assertThat(sql).contains("ORDER BY check_in_date ASC, check_in_time ASC");
        assertThat(paramNames("findByUserIdAndDateRange", params))
                .containsExactly("userId", "startDate", "endDate");
    }

    @Test
    @DisplayName("findByDeptIdAndDateRange：绑定存在，按 dept_id 过滤，人员+日期+时间升序")
    void findByDeptIdAndDateRange绑定() {
        Map<String, Object> params = Map.of("deptId", 9L, "startDate", "2026-12-01", "endDate", "2026-12-31");
        String sql = ms("findByDeptIdAndDateRange").getBoundSql(params).getSql();
        assertThat(sql).contains("AND dept_id = ? AND check_in_date BETWEEN ? AND ?");
        assertThat(sql).contains("ORDER BY user_id ASC, check_in_date ASC, check_in_time ASC");
        assertThat(paramNames("findByDeptIdAndDateRange", params))
                .containsExactly("deptId", "startDate", "endDate");
    }

    @Test
    @DisplayName("existsByUserIdAndDate：绑定存在，COUNT(1) > 0 按 user_id + check_in_date 统计，返回 boolean")
    void existsByUserIdAndDate绑定() {
        MappedStatement ms = ms("existsByUserIdAndDate");
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(boolean.class);
        Map<String, Object> params = Map.of("userId", 1L, "checkDate", "2026-12-01");
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT COUNT(1) > 0 FROM attendance_checkin_record WHERE del_flag = '0'");
        assertThat(sql).contains("AND user_id = ? AND check_in_date = ?");
        assertThat(paramNames("existsByUserIdAndDate", params)).containsExactly("userId", "checkDate");
    }
}