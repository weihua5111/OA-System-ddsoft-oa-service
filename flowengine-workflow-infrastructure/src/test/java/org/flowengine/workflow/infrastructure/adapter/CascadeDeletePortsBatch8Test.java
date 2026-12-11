package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.infrastructure.workflow.adapter.WfFavoriteRepositoryAdapter;
import org.flowengine.workflow.infrastructure.workflow.adapter.WorkflowBadgeRepositoryAdapter;
import org.flowengine.workflow.infrastructure.workflow.mapper.AttachmentMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.BootSettingsMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowButtonConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerColumnMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaVStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.SignalLogMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.step.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.repository.AttachmentRepositoryImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 第八批级联清理端口适配器委托契约（ModelApplicationService.authenticDeleteModel 注入端口化）。
 *
 * <p>锁住：17 个薄委托删除方法单参原样转交、影响行数不做加工；
 * 物理删除与逻辑删除刻意分立（FlowButtonConfig/StepDefinition）；
 * ProcInfo findAllByModelKey 逐字段转换与 null 列表口径、updateProcInstConfig 八参透传。
 * 删除顺序由 application 行为锁定测试承载，本文件只锁适配器委托本身。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("级联清理端口适配器委托契约（第八批）")
@Tag("dev")
class CascadeDeletePortsBatch8Test {

    private static final String KEY = "leaveProcess";
    private static final String INST = "inst-001";
    private static final String PROC = "proc-001";

    @Mock
    private AttachmentMapper attachmentMapper;
    @Mock
    private ProcTaskMapper procTaskMapper;
    @Mock
    private SignalLogMapper signalLogMapper;
    @Mock
    private ProcFavoriteMapper procFavoriteMapper;
    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowBadgeMapper badgeMapper;
    @Mock
    private InstStepMapper instStepMapper;
    @Mock
    private WfSubscribeMapper wfSubscribeMapper;
    @Mock
    private BootSettingsMapper bootSettingsMapper;
    @Mock
    private FlowButtonConfigMapper flowButtonConfigMapper;
    @Mock
    private FlowLedgerConfigMapper flowLedgerConfigMapper;
    @Mock
    private FlowLedgerColumnMapper columnMapper;
    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.WfFavoriteMapper wfFavoriteMapper;
    @Mock
    private ProcessAuthorityMapper processAuthorityMapper;
    @Mock
    private ProcessOperateLogMapper processOperateLogMapper;
    @Mock
    private StepDefinitionMapper stepDefinitionMapper;
    @Mock
    private OaStepMapper oaStepMapper;
    @Mock
    private OaVStepMapper oaVStepMapper;
    @Mock
    private ProcInfoMapper procInfoMapper;

    @Test
    @DisplayName("AttachmentRepository.deleteByProcKey：单参原样转交，行数不做加工")
    void 附件按key删除() {
        AttachmentRepositoryImpl adapter = new AttachmentRepositoryImpl(attachmentMapper);
        when(attachmentMapper.deleteByProcKey(KEY)).thenReturn(2);
        assertThat(adapter.deleteByProcKey(KEY)).isEqualTo(2);
        verify(attachmentMapper).deleteByProcKey(KEY);
    }

    @Test
    @DisplayName("ProcTaskRepository.deleteByProcKey：新端口薄委托，异常不吞")
    void 任务按key删除() {
        ProcTaskRepositoryAdapter adapter = new ProcTaskRepositoryAdapter(procTaskMapper);
        when(procTaskMapper.deleteByProcKey(KEY)).thenReturn(3);
        assertThat(adapter.deleteByProcKey(KEY)).isEqualTo(3);
        verify(procTaskMapper).deleteByProcKey(KEY);

        when(procTaskMapper.deleteByProcKey("bad")).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.deleteByProcKey("bad"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @DisplayName("SignalLogRepository.deleteByProcDefKey：新端口薄委托，异常不吞")
    void 信号日志按key删除() {
        SignalLogRepositoryAdapter adapter = new SignalLogRepositoryAdapter(signalLogMapper);
        when(signalLogMapper.deleteByProcDefKey(KEY)).thenReturn(1);
        assertThat(adapter.deleteByProcDefKey(KEY)).isEqualTo(1);
        verify(signalLogMapper).deleteByProcDefKey(KEY);

        when(signalLogMapper.deleteByProcDefKey("bad")).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.deleteByProcDefKey("bad"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @DisplayName("ProcFavoriteRepository.deleteByProcKey：新端口薄委托（与 WfFavorite 不同表）")
    void 流程收藏按key删除() {
        ProcFavoriteRepositoryAdapter adapter = new ProcFavoriteRepositoryAdapter(procFavoriteMapper);
        when(procFavoriteMapper.deleteByProcKey(KEY)).thenReturn(1);
        assertThat(adapter.deleteByProcKey(KEY)).isEqualTo(1);
        verify(procFavoriteMapper).deleteByProcKey(KEY);
        verifyNoMoreInteractions(procFavoriteMapper);
    }

    @Test
    @DisplayName("WorkflowBadgeRepository.deleteByProcId：单参原样转交")
    void 角标按procId删除() {
        WorkflowBadgeRepositoryAdapter adapter = new WorkflowBadgeRepositoryAdapter(badgeMapper);
        when(badgeMapper.deleteByProcId(PROC)).thenReturn(1);
        assertThat(adapter.deleteByProcId(PROC)).isEqualTo(1);
        verify(badgeMapper).deleteByProcId(PROC);
    }

    @Test
    @DisplayName("InstStepQueryRepository.deleteByInstId：无守卫原样转交（与带守卫的写侧端口分立）")
    void 步骤按实例删除无守卫() {
        InstStepQueryRepositoryAdapter adapter = new InstStepQueryRepositoryAdapter(instStepMapper);
        when(instStepMapper.deleteByInstId(INST)).thenReturn(4);
        assertThat(adapter.deleteByInstId(INST)).isEqualTo(4);
        verify(instStepMapper).deleteByInstId(INST);

        adapter.deleteByInstId(" ");
        verify(instStepMapper).deleteByInstId(" ");
    }

    @Test
    @DisplayName("WfSubscribeRepository.deleteByProcKey：单参原样转交")
    void 订阅按key删除() {
        WfSubscribeRepositoryAdapter adapter = new WfSubscribeRepositoryAdapter(wfSubscribeMapper);
        when(wfSubscribeMapper.deleteByProcKey(KEY)).thenReturn(1);
        assertThat(adapter.deleteByProcKey(KEY)).isEqualTo(1);
        verify(wfSubscribeMapper).deleteByProcKey(KEY);
    }

    @Test
    @DisplayName("BootSettingsRepository.deleteByDefinitionId：单参原样转交")
    void 引导配置按定义删除() {
        BootSettingsRepositoryAdapter adapter = new BootSettingsRepositoryAdapter(bootSettingsMapper);
        when(bootSettingsMapper.deleteByDefinitionId(PROC)).thenReturn(1);
        assertThat(adapter.deleteByDefinitionId(PROC)).isEqualTo(1);
        verify(bootSettingsMapper).deleteByDefinitionId(PROC);
    }

    @Test
    @DisplayName("FlowButtonConfigRepository.deletePhysicallyByDefinitionId：物理删除，不走逻辑删除 SQL")
    void 按钮配置物理删除() {
        FlowButtonConfigRepositoryAdapter adapter = new FlowButtonConfigRepositoryAdapter(flowButtonConfigMapper);
        when(flowButtonConfigMapper.deletePhysicallyByDefinitionId(PROC)).thenReturn(2);
        assertThat(adapter.deletePhysicallyByDefinitionId(PROC)).isEqualTo(2);
        verify(flowButtonConfigMapper).deletePhysicallyByDefinitionId(PROC);
        verifyNoMoreInteractions(flowButtonConfigMapper);
    }

    @Test
    @DisplayName("FlowLedgerConfig/ColumnRepository.deleteByFlowId：单参原样转交")
    void 台账配置按flowId删除() {
        FlowLedgerConfigRepositoryAdapter configAdapter = new FlowLedgerConfigRepositoryAdapter(flowLedgerConfigMapper);
        when(flowLedgerConfigMapper.deleteByFlowId(KEY)).thenReturn(1);
        assertThat(configAdapter.deleteByFlowId(KEY)).isEqualTo(1);
        verify(flowLedgerConfigMapper).deleteByFlowId(KEY);

        FlowLedgerColumnRepositoryAdapter columnAdapter = new FlowLedgerColumnRepositoryAdapter(columnMapper);
        when(columnMapper.deleteByFlowId(KEY)).thenReturn(5);
        assertThat(columnAdapter.deleteByFlowId(KEY)).isEqualTo(5);
        verify(columnMapper).deleteByFlowId(KEY);
    }

    @Test
    @DisplayName("WfFavoriteRepository.deleteByProcKey：单参原样转交")
    void 收藏按key删除() {
        WfFavoriteRepositoryAdapter adapter = new WfFavoriteRepositoryAdapter(wfFavoriteMapper);
        when(wfFavoriteMapper.deleteByProcKey(KEY)).thenReturn(1);
        assertThat(adapter.deleteByProcKey(KEY)).isEqualTo(1);
        verify(wfFavoriteMapper).deleteByProcKey(KEY);
    }

    @Test
    @DisplayName("ProcessAuthorityRepository.deletePhysicallyByFlowId：单参原样转交")
    void 流程权限物理删除() {
        ProcessAuthorityRepositoryAdapter adapter = new ProcessAuthorityRepositoryAdapter(processAuthorityMapper);
        when(processAuthorityMapper.deletePhysicallyByFlowId(KEY)).thenReturn(6);
        assertThat(adapter.deletePhysicallyByFlowId(KEY)).isEqualTo(6);
        verify(processAuthorityMapper).deletePhysicallyByFlowId(KEY);
    }

    @Test
    @DisplayName("ProcessOperateLogRepository.deleteByProcKey：单参原样转交")
    void 操作日志按key删除() {
        ProcessOperateLogRepositoryAdapter adapter = new ProcessOperateLogRepositoryAdapter(processOperateLogMapper);
        when(processOperateLogMapper.deleteByProcKey(KEY)).thenReturn(7);
        assertThat(adapter.deleteByProcKey(KEY)).isEqualTo(7);
        verify(processOperateLogMapper).deleteByProcKey(KEY);
    }

    @Test
    @DisplayName("StepDefinitionRepository.deletePhysicallyByDefinitionId：物理删除，不走 Wrapper 逻辑删除")
    void 步骤定义物理删除() {
        StepDefinitionRepositoryAdapter adapter = new StepDefinitionRepositoryAdapter(
                org.mockito.Mockito.mock(org.flowengine.workflow.infrastructure.workflow.mapper.StepDefinitionMapper.class),
                stepDefinitionMapper);
        when(stepDefinitionMapper.deletePhysicallyByDefinitionId(PROC)).thenReturn(2);
        assertThat(adapter.deletePhysicallyByDefinitionId(PROC)).isEqualTo(2);
        verify(stepDefinitionMapper).deletePhysicallyByDefinitionId(PROC);
        verifyNoMoreInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("OaStepRepository.deletePhysicallyByModelId / OaVStepRepository.deleteByModelId：单参原样转交")
    void OA步骤按模型删除() {
        OaStepRepositoryAdapter stepAdapter = new OaStepRepositoryAdapter(oaStepMapper);
        when(oaStepMapper.deletePhysicallyByModelId("5")).thenReturn(1);
        assertThat(stepAdapter.deletePhysicallyByModelId("5")).isEqualTo(1);
        verify(oaStepMapper).deletePhysicallyByModelId("5");

        OaVStepRepositoryAdapter vstepAdapter = new OaVStepRepositoryAdapter(oaVStepMapper);
        when(oaVStepMapper.deleteByModelId("5")).thenReturn(1);
        assertThat(vstepAdapter.deleteByModelId("5")).isEqualTo(1);
        verify(oaVStepMapper).deleteByModelId("5");
    }

    @Test
    @DisplayName("ProcInfoRepository.findAllByModelKey：自定义 SQL 原样转交，procId/deployid 逐字段转换")
    void 部署记录按key查询() {
        ProcInfoRepositoryAdapter adapter = new ProcInfoRepositoryAdapter(procInfoMapper);
        ProcInfoPO po = new ProcInfoPO();
        po.setProcId(PROC);
        po.setDeployid("dep-1");
        when(procInfoMapper.selectAllByModelKey(KEY)).thenReturn(List.of(po));

        List<ProcInfo> result = adapter.findAllByModelKey(KEY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProcId()).isEqualTo(PROC);
        assertThat(result.get(0).getDeployid()).isEqualTo("dep-1");
        verify(procInfoMapper).selectAllByModelKey(KEY);
    }

    @Test
    @DisplayName("ProcInfoRepository.findAllByModelKey：Mapper 返回 null 时返回空列表")
    void 部署记录null列表口径() {
        ProcInfoRepositoryAdapter adapter = new ProcInfoRepositoryAdapter(procInfoMapper);
        when(procInfoMapper.selectAllByModelKey("none")).thenReturn(null);
        assertThat(adapter.findAllByModelKey("none")).isEmpty();
    }

    @Test
    @DisplayName("ProcInfoRepository.updateProcInstConfig：八参原样转交，0 行不做加工")
    void 实例配置八参透传() {
        ProcInfoRepositoryAdapter adapter = new ProcInfoRepositoryAdapter(procInfoMapper);
        when(procInfoMapper.updateProcInstConfig("p1", 1, 0, "a", "b", "top", "2", "90")).thenReturn(1);
        assertThat(adapter.updateProcInstConfig("p1", 1, 0, "a", "b", "top", "2", "90")).isEqualTo(1);
        verify(procInfoMapper).updateProcInstConfig("p1", 1, 0, "a", "b", "top", "2", "90");

        when(procInfoMapper.updateProcInstConfig("p2", null, null, null, null, null, null, null)).thenReturn(0);
        assertThat(adapter.updateProcInstConfig("p2", null, null, null, null, null, null, null)).isZero();
    }
}