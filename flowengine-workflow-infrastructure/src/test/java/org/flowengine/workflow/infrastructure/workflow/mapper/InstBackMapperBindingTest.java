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
 * {@link InstBackMapper} 注解 SQL 绑定存在性与列名回归守卫。
 *
 * <p>存量缺陷：selectByInstId / selectLatestByInstId / selectByToUserId / countByInstId
 * 既无 @Select 也无 XML statement，运行期首次调用即抛 Invalid bound statement (not found)。
 * 本用例用 MyBatis MapperAnnotationBuilder 解析 mapper，断言四个 MappedStatement 均已注册、
 * 表名与列名取自 InstBackPO（fe_wf_inst_back，无 del_flag），最新口径为 back_time DESC LIMIT 1。
 */
@Tag("dev")
@DisplayName("InstBackMapper 四方法 SQL 绑定存在且列名正确")
class InstBackMapperBindingTest {

    private static final String NS =
            "org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        new MapperAnnotationBuilder(configuration, InstBackMapper.class).parse();
    }

    private static String sqlOf(String method, Map<String, Object> params) {
        assertThat(configuration.hasStatement(NS + method))
                .as("MappedStatement 应已注册: " + method).isTrue();
        MappedStatement ms = configuration.getMappedStatement(NS + method);
        return ms.getBoundSql(params).getSql();
    }

    @Test
    @DisplayName("selectByInstId：绑定存在，取 fe_wf_inst_back 全 PO 列，按 inst_id 过滤 + back_time 倒序")
    void selectByInstId绑定与列名() {
        String sql = sqlOf("selectByInstId", Map.of("instId", "inst-001"));
        assertThat(sql).contains("FROM fe_wf_inst_back");
        assertThat(sql).contains("inst_id", "from_step_id", "from_step_name", "from_user_id",
                "to_step_id", "to_step_name", "to_user_id", "back_time", "to_task_id",
                "opinion", "back_type", "from_user_name", "to_user_name", "create_time");
        assertThat(sql).contains("WHERE inst_id = ?");
        assertThat(sql).contains("ORDER BY back_time DESC");
        assertThat(sql).doesNotContain("del_flag");
    }

    @Test
    @DisplayName("selectLatestByInstId：绑定存在，back_time 倒序 LIMIT 1")
    void selectLatestByInstId绑定与最新口径() {
        String sql = sqlOf("selectLatestByInstId", Map.of("instId", "inst-001"));
        assertThat(sql).contains("FROM fe_wf_inst_back");
        assertThat(sql).contains("WHERE inst_id = ?");
        assertThat(sql).contains("ORDER BY back_time DESC");
        assertThat(sql).contains("LIMIT 1");
    }

    @Test
    @DisplayName("selectByToUserId：绑定存在，按 to_user_id 过滤")
    void selectByToUserId绑定与列名() {
        String sql = sqlOf("selectByToUserId", Map.of("toUserId", "2002"));
        assertThat(sql).contains("FROM fe_wf_inst_back");
        assertThat(sql).contains("WHERE to_user_id = ?");
        assertThat(sql).contains("to_step_id", "back_time", "create_time");
    }

    @Test
    @DisplayName("countByInstId：绑定存在，COUNT(*) 按 inst_id 统计")
    void countByInstId绑定() {
        String sql = sqlOf("countByInstId", Map.of("instId", "inst-001"));
        assertThat(sql).contains("SELECT COUNT(*)");
        assertThat(sql).contains("FROM fe_wf_inst_back");
        assertThat(sql).contains("WHERE inst_id = ?");
    }
}