package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepSignUserRepositoryAdapter} 第五批新增方法的委托契约测试
 * （TaskQueryService / ProcessInstancePurgeService 注入端口化）。
 *
 * <p>钉死薄委托：待办/已办查询参数原样透传（offset/limit 语义由调用方承载）、
 * PO→领域逐字段转换不丢字段、null 列表原样返回 null、计数与删除行数不加工。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSignUserRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class StepSignUserRepositoryAdapterBatch5Test {

    private static final String INST_ID = "inst-001";
    private static final String TASK_ID = "task-001";
    private static final LocalDateTime CREATE_TIME = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private StepSignUserRepositoryAdapter adapter;

    private static StepSignUserPO po(String taskId, String instId) {
        StepSignUserPO po = new StepSignUserPO();
        po.setTaskId(taskId);
        po.setInstid(instId);
        po.setStepid("step-001");
        po.setUserId("100");
        po.setUserType(1);
        po.setDealStatus(0);
        po.setCreateTime(CREATE_TIME);
        po.setProcKey("pk-001");
        return po;
    }

    @Test
    @DisplayName("listByUserId：selectByUserId 原样转交，PO→领域逐字段（含 instid/stepid 兼容访问器）")
    void listByUserId薄委托与字段映射() {
        when(stepSignUserMapper.selectByUserId("100")).thenReturn(List.of(po(TASK_ID, INST_ID)));

        List<StepSignUser> rows = adapter.listByUserId("100");

        assertThat(rows).hasSize(1);
        StepSignUser row = rows.get(0);
        assertThat(row.getTaskId()).isEqualTo(TASK_ID);
        assertThat(row.getInstid()).isEqualTo(INST_ID);
        assertThat(row.getStepid()).isEqualTo("step-001");
        assertThat(row.getUserId()).isEqualTo("100");
        assertThat(row.getUserType()).isEqualTo(1);
        assertThat(row.getDealStatus()).isEqualTo(0);
        assertThat(row.getCreateTime()).isEqualTo(CREATE_TIME);
        assertThat(row.getProcKey()).isEqualTo("pk-001");
        verify(stepSignUserMapper).selectByUserId("100");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listByUserId：Mapper 返回 null 时原样返回 null（薄委托不兜底）")
    void listByUserId_null原样透传() {
        when(stepSignUserMapper.selectByUserId("100")).thenReturn(null);

        assertThat(adapter.listByUserId("100")).isNull();
    }

    @Test
    @DisplayName("listDoneByUserId：三参原样转交 selectDoneByUserId（offset/limit 不做折算）")
    void listDoneByUserId三参透传() {
        when(stepSignUserMapper.selectDoneByUserId("100", 20, 10)).thenReturn(List.of(po(TASK_ID, INST_ID)));

        List<StepSignUser> rows = adapter.listDoneByUserId("100", 20, 10);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getTaskId()).isEqualTo(TASK_ID);
        verify(stepSignUserMapper).selectDoneByUserId("100", 20, 10);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("countDoneByUserId：计数原样透传")
    void countDoneByUserId薄委托() {
        when(stepSignUserMapper.countDoneByUserId("100")).thenReturn(42L);

        assertThat(adapter.countDoneByUserId("100")).isEqualTo(42L);
        verify(stepSignUserMapper).countDoneByUserId("100");
    }

    @Test
    @DisplayName("listTodoByUserIdPage：三参原样转交 selectTodoByUserIdPage")
    void listTodoByUserIdPage三参透传() {
        when(stepSignUserMapper.selectTodoByUserIdPage("100", 0, 10)).thenReturn(List.of(po(TASK_ID, INST_ID)));

        List<StepSignUser> rows = adapter.listTodoByUserIdPage("100", 0, 10);

        assertThat(rows).hasSize(1);
        verify(stepSignUserMapper).selectTodoByUserIdPage("100", 0, 10);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("countTodoByUserId：计数原样透传")
    void countTodoByUserId薄委托() {
        when(stepSignUserMapper.countTodoByUserId("100")).thenReturn(7L);

        assertThat(adapter.countTodoByUserId("100")).isEqualTo(7L);
        verify(stepSignUserMapper).countTodoByUserId("100");
    }

    @Test
    @DisplayName("deleteByInstId：单参原样转交，删除行数不加工，异常不吞")
    void deleteByInstId薄委托() {
        when(stepSignUserMapper.deleteByInstId(INST_ID)).thenReturn(5);

        assertThat(adapter.deleteByInstId(INST_ID)).isEqualTo(5);
        verify(stepSignUserMapper).deleteByInstId(INST_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listByUserId：Mapper 异常原样上抛")
    void listByUserId异常不吞() {
        when(stepSignUserMapper.selectByUserId("100")).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.listByUserId("100"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}