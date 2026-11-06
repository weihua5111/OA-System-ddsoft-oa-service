package org.flowengine.okr.infrastructure.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
import org.flowengine.okr.infrastructure.integration.OkrProjectGatewayImpl;
import org.flowengine.okr.infrastructure.integration.mapper.OaProjectReadMapper;
import org.flowengine.okr.infrastructure.integration.po.OaProjectReadPO;
import org.flowengine.okr.infrastructure.support.OkrWrapperSqlTester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 项目域网关测试（方案 §1.2 决策 P3：OKR 对项目<b>只读</b>）。
 *
 * <p>20261106-chenweihua：本类守三件事：
 * <ol>
 *   <li>投影字段齐全——项目名缺失会让目标详情页的「关联项目」显示成空白；</li>
 *   <li>状态中文名对自由字符串只做已知映射、未知值原样透出（不臆造项目域没有的档位）；</li>
 *   <li>类型不规范的外域列（{@code manager_id varchar}）在网关内收敛，
 *       且非数字内容降级为 null 而不是让整页报错。</li>
 * </ol>
 * 以及一条性能红线：选择器必须有返回上限。
 */
@Tag("dev")
@DisplayName("OKR 项目域网关")
class OkrProjectGatewayImplTest {

    private OaProjectReadMapper mapper;
    private OkrProjectGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        OkrWrapperSqlTester.register(OaProjectReadPO.class);
        mapper = mock(OaProjectReadMapper.class);
        gateway = new OkrProjectGatewayImpl(mapper);
    }

    private OaProjectReadPO project(Long id, String status, String managerId) {
        return new OaProjectReadPO()
                .setId(id).setProjectNo("PRJ-" + id).setProjectName("项目" + id)
                .setProgress(45).setStatus(status).setManagerId(managerId)
                .setStartDate(LocalDate.of(2026, 3, 1)).setEndDate(LocalDate.of(2026, 6, 30))
                .setBudget(new BigDecimal("120.00")).setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
    }

    @Nested
    @Tag("dev")
    @DisplayName("批量读投影")
    class MapProjects {

        @Test
        @Tag("dev")
        @DisplayName("入参为空：不打库")
        void emptyInputShouldNotQuery() {
            assertTrue(gateway.mapProjects(null).isEmpty());
            assertTrue(gateway.mapProjects(List.of()).isEmpty());
            verifyNoInteractions(mapper);
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 外域表只读：查询必须带 del_flag='0'（该列实测是 varchar）")
        void shouldFilterDeletedProjects() {
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, "1", "1001")));

            gateway.mapProjects(List.of(1L));

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            LambdaQueryWrapper<OaProjectReadPO> wrapper = captor.getValue();
            assertTrue(wrapper.getSqlSegment().contains("del_flag"),
                    "实际 SQL 片段：" + wrapper.getSqlSegment());
            assertTrue(wrapper.getParamNameValuePairs().containsValue("0"),
                    "del_flag 的取值必须是字符串 \"0\"：fe_oa_project 该列是 varchar，不能照抄 collab_task 的整型写法");
        }

        @Test
        @Tag("dev")
        @DisplayName("投影字段齐全，目标详情页不需要再回查项目域")
        void shouldProjectAllDisplayFields() {
            when(mapper.selectList(any())).thenReturn(List.of(project(9L, "running", "1001")));

            OkrProjectBriefDTO dto = gateway.mapProjects(List.of(9L)).get(9L);

            assertEquals(9L, dto.getProjectId());
            assertEquals("PRJ-9", dto.getProjectNo());
            assertEquals("项目9", dto.getProjectName());
            assertEquals(Integer.valueOf(45), dto.getProgress());
            assertEquals("running", dto.getStatus());
            assertEquals(LocalDate.of(2026, 3, 1), dto.getStartDate());
            assertEquals(new BigDecimal("120.00"), dto.getBudget());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("状态中文名")
    class StatusLabel {

        @Test
        @Tag("dev")
        @DisplayName("数字码与英文码两套写法都覆盖（项目域历史上两种都在用）")
        void shouldMapBothCodeStyles() {
            assertLabel("0", "未开始");
            assertLabel("1", "进行中");
            assertLabel("2", "已完成");
            assertLabel("3", "已暂停");
            assertLabel("4", "已取消");
            assertLabel("draft", "草稿");
            assertLabel("in_progress", "进行中");
            assertLabel("finished", "已完成");
            assertLabel("canceled", "已取消");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 未知状态原样透出、空值给「未知」：不臆造项目域没有的档位")
        void unknownShouldPassThrough() {
            assertLabel("archived", "archived");
            assertLabel("", "未知");
            assertLabel(null, "未知");
        }

        private void assertLabel(String raw, String expected) {
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, raw, "1")));
            assertEquals(expected, gateway.mapProjects(List.of(1L)).get(1L).getStatusLabel(),
                    "状态原始值「" + raw + "」应映射为「" + expected + "」");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("负责人 id 收敛")
    class ManagerId {

        @Test
        @Tag("dev")
        @DisplayName("外域 varchar 列在网关内转成 Long，OKR 领域模型不跟着用字符串传人员 id")
        void shouldParseNumericManagerId() {
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, "1", " 1001 ")));

            assertEquals(Long.valueOf(1001L), gateway.mapProjects(List.of(1L)).get(1L).getManagerId());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 非数字/空值降级为 null：负责人只是展示字段，不该让整个列表 500")
        void shouldDegradeOnBadManagerId() {
            when(mapper.selectList(any())).thenReturn(List.of(
                    project(1L, "1", "not-a-number"), project(2L, "1", ""), project(3L, "1", null)));

            var result = gateway.mapProjects(List.of(1L, 2L, 3L));

            assertNull(result.get(1L).getManagerId());
            assertNull(result.get(2L).getManagerId());
            assertNull(result.get(3L).getManagerId());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("项目选择器")
    class Selectable {

        @Test
        @Tag("dev")
        @DisplayName("关键词同时匹配名称与编号（只匹配名称会让按编号搜的人搜不到）")
        void keywordShouldMatchNameOrNo() {
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, "1", "1")));

            gateway.listSelectable(" PRJ-7 ", 20);

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            String sql = captor.getValue().getSqlSegment();
            // 嵌套的 and(w -> ...or... ) 会自带一份参数表，所以这里只看结构：
            // 两个列都出现、且由 OR 连起来，才是「名称或编号取并集」
            assertTrue(sql.contains("project_name LIKE"), "名称列要参与匹配，实际 SQL 片段：" + sql);
            assertTrue(sql.contains("project_no LIKE"), "编号列要参与匹配，实际 SQL 片段：" + sql);
            assertTrue(sql.contains(" OR "), "两列之间是并集而不是交集，实际 SQL 片段：" + sql);
        }

        @Test
        @Tag("dev")
        @DisplayName("无关键词时按创建时间倒序（返回最新的，而不是按 id 升序的历史项目）")
        void shouldOrderByCreateTimeWhenNoKeyword() {
            when(mapper.selectList(any())).thenReturn(List.of());

            gateway.listSelectable(null, 20);

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            assertTrue(captor.getValue().getSqlSegment().contains("ORDER BY create_time DESC"),
                    "实际 SQL 片段：" + captor.getValue().getSqlSegment());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 返回上限被夹住：超大 limit 不能把整表拉进内存（规范 §3.1 分页有界）")
        void limitShouldBeCapped() {
            when(mapper.selectList(any())).thenReturn(List.of());

            gateway.listSelectable("x", 999_999);

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            assertTrue(captor.getValue().getSqlSegment().contains("limit 200"),
                    "超过上限必须夹到 200，实际 SQL 片段：" + captor.getValue().getSqlSegment());
        }

        @Test
        @Tag("dev")
        @DisplayName("limit 非正数回落默认值，而不是生成非法的 limit 0")
        void nonPositiveLimitShouldFallBack() {
            when(mapper.selectList(any())).thenReturn(List.of());

            gateway.listSelectable("x", 0);

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            assertTrue(captor.getValue().getSqlSegment().contains("limit 50"),
                    "实际 SQL 片段：" + captor.getValue().getSqlSegment());
        }
    }
}
