package org.flowengine.okr.infrastructure.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.infrastructure.integration.mapper.CollabTaskReadMapper;
import org.flowengine.okr.infrastructure.integration.po.CollabTaskPO;
import org.flowengine.okr.infrastructure.support.OkrWrapperSqlTester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 任务域网关测试（方案 §5.2 跨域唯一通道）。
 *
 * <p>20261106-chenweihua：本类守的是三条<b>口径</b>而不是 CRUD：
 * <ol>
 *   <li>状态中文名的解析只发生在网关内——OKR 侧自己解释任务 9 态必然与任务页面分叉；</li>
 *   <li>只有 6（已完成）算完成，取消(8)/结束(9) 是「终结但未达成」；</li>
 *   <li>已终结的任务不再计逾期。</li>
 * </ol>
 * 后两条直接决定 KR 详情页「任务全完成但指标未更新」的提醒是否可信：
 * 把「已取消」也算成完成，被取消的任务会让 KR 看起来有进展，污染考核口径。
 *
 * <p>用 mock 的 Mapper 而不是真库：本类测的是「投影与判定」，与 SQL 无关。
 */
@Tag("dev")
@DisplayName("OKR 任务域网关")
class OkrTaskGatewayImplTest {

    private CollabTaskReadMapper mapper;
    private OkrTaskGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        OkrWrapperSqlTester.register(CollabTaskPO.class);
        mapper = mock(CollabTaskReadMapper.class);
        gateway = new OkrTaskGatewayImpl(mapper);
    }

    private CollabTaskPO task(Long id, Integer status, LocalDateTime dueDate) {
        return new CollabTaskPO()
                .setId(id).setTaskNo("T-" + id).setTitle("任务" + id)
                .setStatus(status).setPriority(2).setProgress(60)
                .setOwnerId(1000L).setDueDate(dueDate);
    }

    @Nested
    @Tag("dev")
    @DisplayName("批量读投影")
    class MapBriefs {

        @Test
        @Tag("dev")
        @DisplayName("入参为空：直接返回空 Map，不打库")
        void emptyInputShouldNotQuery() {
            assertTrue(gateway.mapTaskBriefs(null).isEmpty());
            assertTrue(gateway.mapTaskBriefs(List.of()).isEmpty());
            verifyNoInteractions(mapper);
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 只查未删除的行（collab_task.del_flag 是 integer 0/1）")
        void shouldFilterDeletedRows() {
            when(mapper.selectList(any())).thenReturn(List.of(task(1L, 3, null)));

            gateway.mapTaskBriefs(List.of(1L));

            ArgumentCaptor<LambdaQueryWrapper<CollabTaskPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            String sql = captor.getValue().getSqlSegment();
            assertTrue(sql.contains("del_flag"), "必须带 del_flag 条件，否则已删除任务会出现在 KR 任务面板里，实际：" + sql);
            assertTrue(captor.getValue().getParamNameValuePairs().containsValue(0),
                    "del_flag 的取值必须是整型 0：collab_task 该列是 integer，与 fe_okr_* 的 char '0' 不同");
        }

        @Test
        @Tag("dev")
        @DisplayName("id 去重且剔除 null：IN 列表既不该有重复也不该有 null")
        void shouldDeduplicateIds() {
            when(mapper.selectList(any())).thenReturn(List.of());

            gateway.mapTaskBriefs(java.util.Arrays.asList(5L, 5L, null, 6L));

            ArgumentCaptor<LambdaQueryWrapper<CollabTaskPO>> captor = ArgumentCaptor.captor();
            verify(mapper).selectList(captor.capture());
            // IN 的参数是在渲染 SQL 时才落进参数表的，先取 SQL 片段再看参数
            String sql = captor.getValue().getSqlSegment();
            var values = captor.getValue().getParamNameValuePairs().values();
            assertTrue(values.contains(5L) && values.contains(6L),
                    "两个 id 都要进 IN，实际 SQL 片段：" + sql + "，参数：" + values);
            assertEquals(3, values.stream().filter(java.util.Objects::nonNull).count(),
                    "重复的 5 只该出现一次，加上 del_flag 共 3 个参数，实际参数：" + values);
            assertTrue(!values.contains(null), "IN 列表混进 null 会让 SQL 语义不可预期，实际参数：" + values);
        }

        @Test
        @Tag("dev")
        @DisplayName("9 态中文名逐一对齐任务域，未知码给「未知」而不是空串")
        void shouldLabelAllNineStatuses() {
            String[] expected = {"草稿", "待开始", "进行中", "待提交", "待验收",
                    "已完成", "已暂停", "已取消", "已结束"};
            for (int code = 1; code <= 9; code++) {
                when(mapper.selectList(any())).thenReturn(List.of(task(1L, code, null)));
                assertEquals(expected[code - 1], gateway.mapTaskBriefs(List.of(1L)).get(1L).getStatusLabel(),
                        "状态码 " + code + " 的中文名不对");
            }
            when(mapper.selectList(any())).thenReturn(List.of(task(1L, 99, null)));
            assertEquals("未知", gateway.mapTaskBriefs(List.of(1L)).get(1L).getStatusLabel(),
                    "任务域加了新状态时宁可显示「未知」，也不能让前端出现空白格");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 只有状态 6 算完成；取消(8)/结束(9) 是「终结但未达成」")
        void onlyCompletedCountsAsFinished() {
            when(mapper.selectList(any())).thenReturn(List.of(
                    task(6L, 6, null), task(8L, 8, null), task(9L, 9, null), task(3L, 3, null)));

            Map<Long, OkrTaskBriefDTO> result = gateway.mapTaskBriefs(List.of(6L, 8L, 9L, 3L));

            assertTrue(result.get(6L).getFinished(), "已完成必须是完成");
            assertFalse(result.get(8L).getFinished(), "已取消不能算完成，否则被取消的任务会让 KR 看起来有进展");
            assertFalse(result.get(9L).getFinished(), "已结束不能算完成，同上");
            assertFalse(result.get(3L).getFinished());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 逾期：未终结且已过截止日才算逾期；已终结不再报逾期")
        void overdueOnlyForLiveTasks() {
            LocalDateTime past = LocalDateTime.now().minusDays(3);
            when(mapper.selectList(any())).thenReturn(List.of(
                    task(1L, 3, past), task(2L, 6, past), task(3L, 3, null), task(4L, 8, past)));

            Map<Long, OkrTaskBriefDTO> result = gateway.mapTaskBriefs(List.of(1L, 2L, 3L, 4L));

            assertTrue(result.get(1L).getOverdue(), "进行中且过了截止日应报逾期");
            assertFalse(result.get(2L).getOverdue(), "已完成的任务不该天天报逾期");
            assertFalse(result.get(3L).getOverdue(), "没有截止日不构成逾期");
            assertFalse(result.get(4L).getOverdue(), "已取消的任务报逾期是噪音");
        }

        @Test
        @Tag("dev")
        @DisplayName("映射结果按任务 id 取用，且不透出未投影的列")
        void shouldProjectFixedSize() {
            when(mapper.selectList(any())).thenReturn(List.of(task(7L, 3, null)));

            OkrTaskBriefDTO dto = gateway.mapTaskBriefs(List.of(7L)).get(7L);

            assertEquals(7L, dto.getTaskId());
            assertEquals("T-7", dto.getTaskNo());
            assertEquals("任务7", dto.getTitle());
            assertEquals(Integer.valueOf(60), dto.getProgress(), "进度是只读快照，OKR 侧永不回写");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("一键拆解建任务")
    class CreateBatch {

        private OkrTaskCreateCmd cmd(String title) {
            OkrTaskCreateCmd c = new OkrTaskCreateCmd();
            c.setTitle(title);
            c.setDescription("描述");
            c.setOwnerId(1000L);
            c.setDeptId(101L);
            return c;
        }

        @Test
        @Tag("dev")
        @DisplayName("入参为空：不建任务")
        void emptyInputShouldInsertNothing() {
            assertTrue(gateway.createTasksBatch(null).isEmpty());
            assertTrue(gateway.createTasksBatch(List.of()).isEmpty());
            verifyNoInteractions(mapper);
        }

        @Test
        @Tag("dev")
        @DisplayName("返回「批次内下标 → 任务 id」，供 OKR 侧回写关联行")
        void shouldReturnIndexToId() {
            when(mapper.insert(any(CollabTaskPO.class))).thenAnswer(invocation -> {
                CollabTaskPO po = invocation.getArgument(0);
                // 用标题末位数字造一个可预期的「数据库生成 id」
                po.setId(1_000L + Character.digit(po.getTitle().charAt(po.getTitle().length() - 1), 10));
                return 1;
            });

            Map<Integer, Long> result = gateway.createTasksBatch(List.of(cmd("任务A1"), cmd("任务A2")));

            assertEquals(2, result.size());
            assertEquals(Long.valueOf(1001L), result.get(0));
            assertEquals(Long.valueOf(1002L), result.get(1));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 标题为空即整批失败（不做部分成功，避免半截拆解数据）")
        void blankTitleShouldFailWholeBatch() {
            when(mapper.insert(any(CollabTaskPO.class))).thenReturn(1);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> gateway.createTasksBatch(List.of(cmd("正常任务"), cmd("  "))));

            assertTrue(ex.getMessage().contains("第 2 个"),
                    "报错要指出是第几个任务，否则用户无从定位，实际：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("新任务落「草稿 + 进度 0 + 未删除」，其余字段留给任务域")
        void shouldSeedDraftDefaults() {
            when(mapper.insert(any(CollabTaskPO.class))).thenAnswer(inv -> {
                ((CollabTaskPO) inv.getArgument(0)).setId(1L);
                return 1;
            });

            gateway.createTasksBatch(List.of(cmd("任务A")));

            ArgumentCaptor<CollabTaskPO> captor = ArgumentCaptor.captor();
            verify(mapper).insert(captor.capture());
            CollabTaskPO po = captor.getValue();
            assertEquals(Integer.valueOf(1), po.getStatus(), "入口态是草稿");
            assertEquals(Integer.valueOf(0), po.getProgress());
            assertEquals(Integer.valueOf(0), po.getDelFlag());
            assertEquals("任务A", po.getTitle());
            assertEquals(Long.valueOf(101L), po.getDeptId());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("解绑语义")
    class Unlink {

        @Test
        @Tag("dev")
        @DisplayName("🔴 网关不删任务：解绑只作用于 OKR 侧关联行，本类返回 0 且不碰任务表")
        void shouldNeverDeleteTaskRow() {
            assertEquals(0, gateway.unlink(1L, 2L));
            verifyNoInteractions(mapper);
        }
    }
}
