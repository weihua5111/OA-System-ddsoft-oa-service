package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link TempSignUserRepositoryAdapter} 的委托契约测试（AD-002 第一批）。
 *
 * <p>钉死三件事：
 * <ol>
 *   <li><b>insert 走 BaseMapper.insert 而不是 insertTempSignUser</b>——迁移前调用点
 *       走自动 insert（update_time 落列、del_flag 取对象值），两个 SQL 列集不同，
 *       调错方法就是改落库行为；</li>
 *   <li>领域模型 → PO 逐字段转换不丢字段（含 updateTime/remark 等自动 insert 才落的列）；</li>
 *   <li>isTempSignUser / countPendingByUserId 参数原样透传、不吞异常。</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TempSignUserRepositoryAdapter 委托契约")
@Tag("dev")
class TempSignUserRepositoryAdapterTest {

    private static final String TASK_ID = "task-001";
    private static final String USER_ID = "1001";

    @Mock
    private TempSignUserMapper tempSignUserMapper;

    @InjectMocks
    private TempSignUserRepositoryAdapter adapter;

    @Test
    @DisplayName("insert：委托 BaseMapper.insert（绝非 insertTempSignUser），逐字段转 PO")
    void insert_should_delegate_base_insert_with_all_fields() {
        TempSignUser row = new TempSignUser();
        row.setTempSignUserId("tsu-001");
        row.setInstId("inst-001");
        row.setProcKey("leaveProcess");
        row.setStepId("step-001");
        row.setStepName("部门审批");
        row.setUserId(USER_ID);
        row.setUserName("张三");
        row.setTaskId(null);
        row.setParentTaskId(TASK_ID);
        row.setAddUserId("2001");
        row.setAddUserName("李四");
        row.setAddTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        row.setDealStatus(0);
        row.setValidStatus(1);
        row.setAffectFlow(0);
        row.setDelFlag(0);
        row.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        row.setUpdateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        row.setRemark("备注");
        when(tempSignUserMapper.insert(any(TempSignUserPO.class))).thenReturn(1);

        int affected = adapter.insert(row);

        assertThat(affected).isEqualTo(1);
        ArgumentCaptor<TempSignUserPO> captor = ArgumentCaptor.forClass(TempSignUserPO.class);
        verify(tempSignUserMapper).insert(captor.capture());
        verify(tempSignUserMapper, never()).insertTempSignUser(any(TempSignUserPO.class));
        TempSignUserPO po = captor.getValue();
        assertThat(po.getTempSignUserId()).isEqualTo("tsu-001");
        assertThat(po.getInstId()).isEqualTo("inst-001");
        assertThat(po.getProcKey()).isEqualTo("leaveProcess");
        assertThat(po.getStepId()).isEqualTo("step-001");
        assertThat(po.getStepName()).isEqualTo("部门审批");
        assertThat(po.getUserId()).isEqualTo(USER_ID);
        assertThat(po.getUserName()).isEqualTo("张三");
        assertThat(po.getTaskId()).isNull();
        assertThat(po.getParentTaskId()).isEqualTo(TASK_ID);
        assertThat(po.getAddUserId()).isEqualTo("2001");
        assertThat(po.getAddUserName()).isEqualTo("李四");
        assertThat(po.getAddTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getDealStatus()).isEqualTo(0);
        assertThat(po.getValidStatus()).isEqualTo(1);
        assertThat(po.getAffectFlow()).isEqualTo(0);
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getRemark()).isEqualTo("备注");
        verifyNoMoreInteractions(tempSignUserMapper);
    }

    @Test
    @DisplayName("insert：未设置的字段保持 null（id 由 ASSIGN_ID 生成，适配器不抢填）")
    void insert_should_keep_unset_fields_null() {
        TempSignUser row = new TempSignUser();
        row.setTempSignUserId("tsu-002");
        when(tempSignUserMapper.insert(any(TempSignUserPO.class))).thenReturn(1);

        adapter.insert(row);

        ArgumentCaptor<TempSignUserPO> captor = ArgumentCaptor.forClass(TempSignUserPO.class);
        verify(tempSignUserMapper).insert(captor.capture());
        TempSignUserPO po = captor.getValue();
        assertThat(po.getId()).isNull();
        assertThat(po.getUpdateTime()).isNull();
        assertThat(po.getRemark()).isNull();
        assertThat(po.getDealTime()).isNull();
        assertThat(po.getDealOpinion()).isNull();
        assertThat(po.getApprovalResult()).isNull();
    }

    @Test
    @DisplayName("insert：Mapper 异常原样上抛，不吞不降级")
    void insert_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(tempSignUserMapper.insert(any(TempSignUserPO.class))).thenThrow(boom);

        assertThatThrownBy(() -> adapter.insert(new TempSignUser()))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("isTempSignUser：两参按原顺序透传，布尔结果原样返回")
    void isTempSignUser_should_delegate_verbatim() {
        when(tempSignUserMapper.isTempSignUser(USER_ID, TASK_ID)).thenReturn(true);

        assertThat(adapter.isTempSignUser(USER_ID, TASK_ID)).isTrue();
        verify(tempSignUserMapper).isTempSignUser(USER_ID, TASK_ID);
        verifyNoMoreInteractions(tempSignUserMapper);
    }

    @Test
    @DisplayName("countPendingByUserId：单参透传，计数原样返回")
    void countPendingByUserId_should_delegate_verbatim() {
        when(tempSignUserMapper.countPendingByUserId(USER_ID)).thenReturn(5L);

        assertThat(adapter.countPendingByUserId(USER_ID)).isEqualTo(5L);
        verify(tempSignUserMapper).countPendingByUserId(USER_ID);
        verifyNoMoreInteractions(tempSignUserMapper);
    }

    // ====================  AD-002 第三批新增（TaskSupportService 注入端口化） ====================

    @Test
    @DisplayName("listByInstIdAndStepId：委托 selectByInstIdAndStepId，PO→领域逐字段不丢字段")
    void listByInstIdAndStepId_should_delegate_and_map_all_fields() {
        String instId = "inst-001";
        String stepId = "step-001";
        TempSignUserPO po = new TempSignUserPO();
        po.setId(9L);
        po.setTempSignUserId("tsu-001");
        po.setInstId(instId);
        po.setProcKey("leaveProcess");
        po.setStepId(stepId);
        po.setStepName("部门审批");
        po.setUserId(USER_ID);
        po.setUserName("张三");
        po.setTaskId(TASK_ID);
        po.setParentTaskId("parent-001");
        po.setAddUserId("2001");
        po.setAddUserName("李四");
        po.setAddTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setDealStatus(0);
        po.setDealTime(LocalDateTime.of(2026, 12, 12, 11, 0));
        po.setDealOpinion("同意");
        po.setApprovalResult(1);
        po.setValidStatus(1);
        po.setAffectFlow(0);
        po.setRemark("备注");
        po.setDelFlag(0);
        po.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setUpdateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        when(tempSignUserMapper.selectByInstIdAndStepId(instId, stepId)).thenReturn(java.util.List.of(po));

        java.util.List<TempSignUser> rows = adapter.listByInstIdAndStepId(instId, stepId);

        assertThat(rows).hasSize(1);
        TempSignUser row = rows.get(0);
        assertThat(row.getId()).isEqualTo(9L);
        assertThat(row.getTempSignUserId()).isEqualTo("tsu-001");
        assertThat(row.getInstId()).isEqualTo(instId);
        assertThat(row.getStepId()).isEqualTo(stepId);
        assertThat(row.getUserId()).isEqualTo(USER_ID);
        assertThat(row.getDealStatus()).isEqualTo(0);
        assertThat(row.getValidStatus()).isEqualTo(1);
        assertThat(row.getDelFlag()).isEqualTo(0);
        assertThat(row.getApprovalResult()).isEqualTo(1);
        assertThat(row.getRemark()).isEqualTo("备注");
        assertThat(row.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        verify(tempSignUserMapper).selectByInstIdAndStepId(instId, stepId);
        verifyNoMoreInteractions(tempSignUserMapper);
    }

    @Test
    @DisplayName("listByInstIdAndStepId：Mapper 返回 null 时原样返回 null，不做兜底替换")
    void listByInstIdAndStepId_should_return_null_when_mapper_returns_null() {
        when(tempSignUserMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(null);

        assertThat(adapter.listByInstIdAndStepId("inst-001", "step-001")).isNull();
    }
}