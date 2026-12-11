package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.WfUrgencyChangeLog;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgencyChangeLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgencyChangeLogPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WfUrgencyChangeLogRepositoryAdapter} 的委托契约测试（AD-002 第三批）。
 *
 * <p>钉死三件事：
 * <ol>
 *   <li>insert 走 BaseMapper.insert，领域模型 → PO 逐字段转换不丢字段；</li>
 *   <li>findByInstId / findRecentByInstId 参数原样透传、PO → 领域逐字段转换；</li>
 *   <li>不吞异常、null 列表原样返回 null。</li>
 * </ol>
 *
 * <p>注：Mapper 的 selectByInstId / selectRecentByInstId 存量无 SQL 绑定（运行期必抛），
 * 本测试 mock 掉 Mapper，只验证适配器的委托与转换契约，不触碰真实 SQL 绑定现状。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WfUrgencyChangeLogRepositoryAdapter 委托契约")
@Tag("dev")
class WfUrgencyChangeLogRepositoryAdapterTest {

    private static final String INST_ID = "inst-001";

    @Mock
    private WfUrgencyChangeLogMapper wfUrgencyChangeLogMapper;

    @InjectMocks
    private WfUrgencyChangeLogRepositoryAdapter adapter;

    private static WfUrgencyChangeLog fullDomain() {
        WfUrgencyChangeLog row = new WfUrgencyChangeLog();
        row.setId(9L);
        row.setLogId("log-001");
        row.setInstId(INST_ID);
        row.setProcId("proc-001");
        row.setProcKey("leaveProcess");
        row.setOldUrgency("normal");
        row.setOldUrgencyName("普通");
        row.setNewUrgency("urgent");
        row.setNewUrgencyName("紧急");
        row.setChangeUserId("1001");
        row.setChangeUserName("张三");
        row.setChangeReason("加急处理");
        row.setChangeTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        row.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        row.setTenantId(1L);
        row.setDelFlag(0);
        return row;
    }

    private static WfUrgencyChangeLogPO fullPO() {
        WfUrgencyChangeLogPO po = new WfUrgencyChangeLogPO();
        po.setId(9L);
        po.setLogId("log-001");
        po.setInstId(INST_ID);
        po.setProcId("proc-001");
        po.setProcKey("leaveProcess");
        po.setOldUrgency("normal");
        po.setOldUrgencyName("普通");
        po.setNewUrgency("urgent");
        po.setNewUrgencyName("紧急");
        po.setChangeUserId("1001");
        po.setChangeUserName("张三");
        po.setChangeReason("加急处理");
        po.setChangeTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setTenantId(1L);
        po.setDelFlag(0);
        return po;
    }

    @Test
    @DisplayName("insert：委托 BaseMapper.insert，逐字段转 PO 不丢字段")
    void insert_should_delegate_base_insert_with_all_fields() {
        when(wfUrgencyChangeLogMapper.insert(any(WfUrgencyChangeLogPO.class))).thenReturn(1);

        int affected = adapter.insert(fullDomain());

        assertThat(affected).isEqualTo(1);
        ArgumentCaptor<WfUrgencyChangeLogPO> captor = ArgumentCaptor.forClass(WfUrgencyChangeLogPO.class);
        verify(wfUrgencyChangeLogMapper).insert(captor.capture());
        WfUrgencyChangeLogPO po = captor.getValue();
        assertThat(po.getLogId()).isEqualTo("log-001");
        assertThat(po.getInstId()).isEqualTo(INST_ID);
        assertThat(po.getProcId()).isEqualTo("proc-001");
        assertThat(po.getProcKey()).isEqualTo("leaveProcess");
        assertThat(po.getOldUrgency()).isEqualTo("normal");
        assertThat(po.getOldUrgencyName()).isEqualTo("普通");
        assertThat(po.getNewUrgency()).isEqualTo("urgent");
        assertThat(po.getNewUrgencyName()).isEqualTo("紧急");
        assertThat(po.getChangeUserId()).isEqualTo("1001");
        assertThat(po.getChangeUserName()).isEqualTo("张三");
        assertThat(po.getChangeReason()).isEqualTo("加急处理");
        assertThat(po.getChangeTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getTenantId()).isEqualTo(1L);
        assertThat(po.getDelFlag()).isEqualTo(0);
        verifyNoMoreInteractions(wfUrgencyChangeLogMapper);
    }

    @Test
    @DisplayName("insert：Mapper 异常原样上抛，不吞不降级")
    void insert_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(wfUrgencyChangeLogMapper.insert(any(WfUrgencyChangeLogPO.class))).thenThrow(boom);

        assertThatThrownBy(() -> adapter.insert(fullDomain())).isSameAs(boom);
    }

    @Test
    @DisplayName("findByInstId：委托 selectByInstId，PO→领域逐字段转换")
    void findByInstId_should_delegate_and_map_all_fields() {
        when(wfUrgencyChangeLogMapper.selectByInstId(INST_ID)).thenReturn(List.of(fullPO()));

        List<WfUrgencyChangeLog> rows = adapter.findByInstId(INST_ID);

        assertThat(rows).hasSize(1);
        WfUrgencyChangeLog row = rows.get(0);
        assertThat(row.getId()).isEqualTo(9L);
        assertThat(row.getLogId()).isEqualTo("log-001");
        assertThat(row.getInstId()).isEqualTo(INST_ID);
        assertThat(row.getNewUrgency()).isEqualTo("urgent");
        assertThat(row.getNewUrgencyName()).isEqualTo("紧急");
        assertThat(row.getChangeUserName()).isEqualTo("张三");
        assertThat(row.getTenantId()).isEqualTo(1L);
        assertThat(row.getDelFlag()).isEqualTo(0);
        verify(wfUrgencyChangeLogMapper).selectByInstId(INST_ID);
        verifyNoMoreInteractions(wfUrgencyChangeLogMapper);
    }

    @Test
    @DisplayName("findRecentByInstId：两参按原顺序透传，limit 原样下发")
    void findRecentByInstId_should_delegate_verbatim() {
        when(wfUrgencyChangeLogMapper.selectRecentByInstId(INST_ID, 5)).thenReturn(List.of(fullPO()));

        List<WfUrgencyChangeLog> rows = adapter.findRecentByInstId(INST_ID, 5);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getInstId()).isEqualTo(INST_ID);
        verify(wfUrgencyChangeLogMapper).selectRecentByInstId(INST_ID, 5);
        verifyNoMoreInteractions(wfUrgencyChangeLogMapper);
    }

    @Test
    @DisplayName("读方法：Mapper 返回 null 时原样返回 null，不做兜底替换")
    void reads_should_return_null_when_mapper_returns_null() {
        when(wfUrgencyChangeLogMapper.selectByInstId(INST_ID)).thenReturn(null);
        when(wfUrgencyChangeLogMapper.selectRecentByInstId(INST_ID, 5)).thenReturn(null);

        assertThat(adapter.findByInstId(INST_ID)).isNull();
        assertThat(adapter.findRecentByInstId(INST_ID, 5)).isNull();
    }
}