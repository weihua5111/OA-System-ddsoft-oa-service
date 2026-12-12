package org.flowengine.workflow.infrastructure.workflow.mapper;

import org.apache.ibatis.builder.annotation.MapperAnnotationBuilder;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link WfUrgencyChangeLogMapper} 注解 SQL 绑定存在性与列名回归守卫。
 *
 * <p>存量缺陷：selectByInstId / selectByUserId / selectRecentByInstId 既无 @Select 也无 XML，
 * 运行期首次调用即抛 Invalid bound statement (not found)，WfUrgencyChangeLogRepositoryAdapter
 * 的读路径全部不可用。本用例用 MapperAnnotationBuilder 解析 mapper，断言三个 MappedStatement
 * 均已注册、表/列取自 WfUrgencyChangeLogPO（fe_wf_urgency_change_log），最近口径 change_time DESC + LIMIT。
 */
@Tag("dev")
@DisplayName("WfUrgencyChangeLogMapper 三方法 SQL 绑定存在且列名正确")
class WfUrgencyChangeLogMapperBindingTest {

    private static final String NS =
            "org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgencyChangeLogMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, WfUrgencyChangeLogMapper.class).parse();
    }

    private static String sqlOf(String method, Map<String, Object> params) {
        assertThat(configuration.hasStatement(NS + method))
                .as("MappedStatement 应已注册: " + method).isTrue();
        MappedStatement ms = configuration.getMappedStatement(NS + method);
        return ms.getBoundSql(params).getSql();
    }

    @Test
    @DisplayName("selectByInstId：绑定存在，取全 PO 列，inst_id 过滤 + del_flag 可见性 + change_time 倒序")
    void selectByInstId绑定与列名() {
        String sql = sqlOf("selectByInstId", Map.of("instId", "inst-001"));
        assertThat(sql).contains("FROM fe_wf_urgency_change_log");
        assertThat(sql).contains("log_id", "inst_id", "proc_id", "proc_key", "old_urgency",
                "old_urgency_name", "new_urgency", "new_urgency_name", "change_user_id",
                "change_user_name", "change_reason", "change_time", "create_time", "tenant_id", "del_flag");
        assertThat(sql).contains("WHERE inst_id = ?");
        assertThat(sql).contains("(del_flag = 0 OR del_flag IS NULL)");
        assertThat(sql).contains("ORDER BY change_time DESC");
    }

    @Test
    @DisplayName("selectByUserId：绑定存在，按 change_user_id 过滤（PO 无 user_id 列）")
    void selectByUserId绑定与列名() {
        String sql = sqlOf("selectByUserId", Map.of("userId", "1001"));
        assertThat(sql).contains("FROM fe_wf_urgency_change_log");
        assertThat(sql).contains("WHERE change_user_id = ?");
        assertThat(sql).contains("ORDER BY change_time DESC");
    }

    @Test
    @DisplayName("selectRecentByInstId：绑定存在，change_time 倒序 + LIMIT #{limit}")
    void selectRecentByInstId绑定与最近口径() {
        String sql = sqlOf("selectRecentByInstId", Map.of("instId", "inst-001", "limit", 5));
        assertThat(sql).contains("FROM fe_wf_urgency_change_log");
        assertThat(sql).contains("WHERE inst_id = ?");
        assertThat(sql).contains("ORDER BY change_time DESC");
        assertThat(sql).contains("LIMIT ?");
    }
}