package org.flowengine.okr.infrastructure.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 项目域网关测试（OKR 对项目<b>只读</b>）。
 *
 * <p>20261128-chenweihua：旧项目表 fe_oa_project 下线后改读 pm_project，本类守三件事：
 * <ol>
 *   <li>投影字段齐全——项目名缺失会让目标详情页的「关联项目」显示成空白；</li>
 *   <li>状态中文名只映射 PM 约定的英文码，未知值原样透出；</li>
 *   <li>选择器必须有返回上限（规范 §3.1 分页有界）。</li>
 * </ol>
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

    private OaProjectReadPO project(Long id, String status, Long managerId) {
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
        @DisplayName("外域表只读：查询必须带 del_flag='0'（pm_project 该列是 char(1)）")
        void shouldFilterDeletedProjects() {
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, "active", 1L)));

            gateway.mapProjects(List.of(1L));

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            LambdaQueryWrapper<OaProjectReadPO> wrapper = captor.getValue();
            assertTrue(wrapper.getSqlSegment().contains("del_flag"),
                    "实际 SQL 片段：" + wrapper.getSqlSegment());
            assertTrue(wrapper.getParamNameValuePairs().containsValue("0"),
                    "del_flag 的取值必须是字符串 \"0\"");
        }

        @Test
        @Tag("dev")
        @DisplayName("投影字段齐全，目标详情页不需要再回查项目域")
        void shouldProjectAllDisplayFields() {
            when(mapper.selectList(any())).thenReturn(List.of(project(9L, "active", 1001L)));

            OkrProjectBriefDTO dto = gateway.mapProjects(List.of(9L)).get(9L);

            assertEquals(9L, dto.getProjectId());
            assertEquals("PRJ-9", dto.getProjectNo());
            assertEquals("项目9", dto.getProjectName());
            assertEquals(Integer.valueOf(45), dto.getProgress());
            assertEquals("active", dto.getStatus());
            assertEquals(Long.valueOf(1001L), dto.getManagerId());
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
        @DisplayName("PM 全部状态码都有中文名")
        void shouldMapPmStatusCodes() {
            assertLabel("draft", "草稿");
            assertLabel("pending_review", "待评审");
            assertLabel("reviewing", "评审中");
            assertLabel("approved", "已立项");
            assertLabel("rejected", "已驳回");
            assertLabel("active", "进行中");
            assertLabel("archived", "已归档");
            assertLabel("cancelled", "已取消");
        }

        @Test
        @Tag("dev")
        @DisplayName("未知状态原样透出、空值给「未知」：不臆造项目域没有的档位")
        void unknownShouldPassThrough() {
            assertLabel("legacy_status", "legacy_status");
            assertLabel("", "未知");
            assertLabel(null, "未知");
        }

        private void assertLabel(String raw, String expected) {
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, raw, 1L)));
            assertEquals(expected, gateway.mapProjects(List.of(1L)).get(1L).getStatusLabel(),
                    "状态原始值「" + raw + "」应映射为「" + expected + "」");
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
            when(mapper.selectList(any())).thenReturn(List.of(project(1L, "active", 1L)));

            gateway.listSelectable(" PRJ-7 ", 20);

            ArgumentCaptor<LambdaQueryWrapper<OaProjectReadPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            String sql = captor.getValue().getSqlSegment();
            // 嵌套的 and(w -> ...or... ) 会自带一份参数表，所以这里只看结构：
            // 两个列都出现、且由 OR 连起来，才是「名称或编号取并集」
            assertTrue(sql.contains("name LIKE"), "名称列要参与匹配，实际 SQL 片段：" + sql);
            assertTrue(sql.contains("project_code LIKE"), "编号列要参与匹配，实际 SQL 片段：" + sql);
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
        @DisplayName("返回上限被夹住：超大 limit 不能把整表拉进内存（规范 §3.1 分页有界）")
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
