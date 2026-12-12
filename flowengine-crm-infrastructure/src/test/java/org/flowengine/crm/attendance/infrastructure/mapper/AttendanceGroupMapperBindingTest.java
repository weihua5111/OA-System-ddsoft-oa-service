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
 * {@link AttendanceGroupMapper} 注解 SQL 绑定锁定（#25 裁决后更新为新行为）。
 *
 * <p>findByTimeRange 旧口径「#{currentTime} >= start_time 单参、endTime 被忽略」
 * 已改为双参覆盖判定（start_time <= startTime AND end_time >= endTime）+ ORDER BY id ASC；
 * existsTimeConflict 的 excludeId 双占位与 IS NULL 兜底、返回 boolean 维持现状。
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
    @DisplayName("findByTimeRange：双参覆盖判定（start_time<=startTime AND end_time>=endTime），ORDER BY id ASC + LIMIT 1")
    void findByTimeRange绑定与双参覆盖() {
        MappedStatement ms = ms("findByTimeRange");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceGroupPO.class);
        Map<String, Object> params = Map.of("startTime", "09:30:00", "endTime", "17:30:00");
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT * FROM attendance_group WHERE del_flag = '0'");
        assertThat(sql).contains("AND enable = '1'");
        assertThat(sql).contains("AND start_time <= ?");
        assertThat(sql).contains("AND end_time >= ?");
        assertThat(sql).contains("ORDER BY id ASC LIMIT 1");
        assertThat(paramNames("findByTimeRange", params)).containsExactly("startTime", "endTime");
    }

    @Test
    @DisplayName("#26 新增：findByUserId 经 attendance_group_user uuid 关联过滤 user_id，双 del_flag + enable，按 g.id 升序")
    void findByUserId绑定() {
        MappedStatement ms = ms("findByUserId");
        assertThat(ms.getSqlCommandType()).isEqualTo(SqlCommandType.SELECT);
        assertThat(ms.getResultMaps().get(0).getType()).isEqualTo(AttendanceGroupPO.class);
        Map<String, Object> params = Map.of("userId", 7L);
        String sql = ms.getBoundSql(params).getSql();
        assertThat(sql).contains("SELECT g.* FROM attendance_group g");
        assertThat(sql).contains("JOIN attendance_group_user gu ON gu.uuid = g.uuid AND gu.del_flag = '0'");
        assertThat(sql).contains("WHERE g.del_flag = '0' AND g.enable = '1' AND gu.user_id = ?");
        assertThat(sql).contains("ORDER BY g.id ASC");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(paramNames("findByUserId", params)).containsExactly("userId");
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