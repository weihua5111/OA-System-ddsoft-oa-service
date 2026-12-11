package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.repository.ForwardRecordRepository;
import org.flowengine.workflow.domain.repository.HistoricTaskRepository;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstHoldUpRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.InstinfoUeditorStampRepository;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.junit.jupiter.api.DisplayName;

import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessInstancePurgeService} 行为锁定测试（AD-002 第五批端口化先行）。
 *
 * <p>删除敏感服务：端口化前锁住现状——异常文案逐字、引擎终止原因「thorough-delete」、
 * 15 张关联表的物理删除顺序（明细表 → 主流程表）、主表物理删除收尾、
 * 引擎未运行/无 procInstId 时跳过终止但照常清表。
 * 端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessInstancePurgeService 行为锁定")
@Tag("dev")
class ProcessInstancePurgeServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private StepInstanceRepository stepInstanceRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private TempSignUserRepository tempSignUserRepository;
    @Mock
    private InstCcRepository instCcRepository;
    @Mock
    private ProcOpinionRepository procOpinionRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private ForwardRecordRepository forwardRecordRepository;
    @Mock
    private HistoricTaskRepository historicTaskRepository;
    @Mock
    private WfSubscribeRepository wfSubscribeRepository;
    @Mock
    private WfSubscribeNotifyRepository wfSubscribeNotifyRepository;
    @Mock
    private InstRelatedDataRepository instRelatedDataRepository;
    @Mock
    private InstinfoUeditorStampRepository instinfoUeditorStampRepository;
    @Mock
    private InstHoldUpRepository instHoldUpRepository;
    @Mock
    private InstBackRepository instBackRepository;
    @Mock
    private WfUrgeRecordRepository wfUrgeRecordRepository;

    @InjectMocks
    private ProcessInstancePurgeService service;

    private void givenInstanceExists() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(new InstInfo()));
    }

    private void givenEngineRunning() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        when(flowableEngineGateway.isInstanceRunningInEngine("proc-001")).thenReturn(true);
    }

    @Test
    @DisplayName("instId 为 null：文案「流程实例ID不能为空」，不触发任何查询/删除")
    void 实例ID为null时拒绝且不触发任何依赖() {
        assertThatThrownBy(() -> service.purgeInstance(null, "admin"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");

        verifyNoInteractions(instInfoRepository, stepInstanceRepository, stepSignUserRepository, tempSignUserRepository,
                instCcRepository, procOpinionRepository, attachmentRepository, forwardRecordRepository,
                historicTaskRepository, wfSubscribeRepository, wfSubscribeNotifyRepository,
                instRelatedDataRepository, instinfoUeditorStampRepository, instHoldUpRepository,
                instBackRepository, wfUrgeRecordRepository, flowableEngineGateway);
    }

    @Test
    @DisplayName("instId 为空白：文案「流程实例ID不能为空」，不触发任何查询/删除")
    void 实例ID为空白时拒绝且不触发任何依赖() {
        assertThatThrownBy(() -> service.purgeInstance("   ", "admin"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");

        verifyNoInteractions(instInfoRepository, flowableEngineGateway);
    }

    @Test
    @DisplayName("实例不存在：文案「流程实例不存在 」+instId，引擎与清表都不执行")
    void 实例不存在时拒绝且不清表() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.purgeInstance(INST_ID, "admin"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 " + INST_ID);

        verifyNoInteractions(flowableEngineGateway);
        verify(instCcRepository, never()).deleteByInstId(INST_ID);
        verify(instInfoRepository, never()).physicalDeleteByInstId(INST_ID);
    }

    @Test
    @DisplayName("完整清理：先终止引擎（原因 thorough-delete），再按固定顺序删 15 张关联表，最后物理删主表")
    void 完整清理顺序与引擎终止原因逐字锁定() {
        givenInstanceExists();
        givenEngineRunning();
        when(instInfoRepository.physicalDeleteByInstId(INST_ID)).thenReturn(1);

        service.purgeInstance(INST_ID, "admin");

        InOrder order = inOrder(flowableEngineGateway, instCcRepository, procOpinionRepository,
                attachmentRepository, stepInstanceRepository, stepSignUserRepository, tempSignUserRepository,
                forwardRecordRepository, historicTaskRepository, wfSubscribeRepository, wfSubscribeNotifyRepository,
                instRelatedDataRepository, instinfoUeditorStampRepository, instHoldUpRepository,
                instBackRepository, wfUrgeRecordRepository, instInfoRepository);
        order.verify(instInfoRepository).findByInstId(INST_ID);
        order.verify(flowableEngineGateway).findProcInstIdByBusinessKey(INST_ID);
        order.verify(flowableEngineGateway).isInstanceRunningInEngine("proc-001");
        order.verify(flowableEngineGateway).stopProcessInstance("proc-001", "thorough-delete");
        order.verify(instCcRepository).deleteByInstId(INST_ID);
        order.verify(procOpinionRepository).deleteByInstId(INST_ID);
        order.verify(attachmentRepository).deleteByInstId(INST_ID);
        order.verify(stepInstanceRepository).deleteByProcessInstanceId(INST_ID);
        order.verify(stepSignUserRepository).deleteByInstId(INST_ID);
        order.verify(tempSignUserRepository).deleteByInstId(INST_ID);
        order.verify(forwardRecordRepository).deleteByInstId(INST_ID);
        order.verify(historicTaskRepository).deleteByInstId(INST_ID);
        order.verify(wfSubscribeRepository).deleteByInstId(INST_ID);
        order.verify(wfSubscribeNotifyRepository).deleteByInstId(INST_ID);
        order.verify(instRelatedDataRepository).deleteByInstId(INST_ID);
        order.verify(instinfoUeditorStampRepository).deleteByInstId(INST_ID);
        order.verify(instHoldUpRepository).deleteByInstId(INST_ID);
        order.verify(instBackRepository).deleteByInstId(INST_ID);
        order.verify(wfUrgeRecordRepository).deleteByInstId(INST_ID);
        order.verify(instInfoRepository).physicalDeleteByInstId(INST_ID);
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("procInstId 为 null：跳过引擎运行判定与终止，关联表照常清理")
    void 引擎无实例时跳过终止但照常清表() {
        givenInstanceExists();
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);

        service.purgeInstance(INST_ID, "admin");

        verify(flowableEngineGateway, never()).isInstanceRunningInEngine(org.mockito.ArgumentMatchers.anyString());
        verify(flowableEngineGateway, never()).stopProcessInstance(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        verify(instCcRepository).deleteByInstId(INST_ID);
        verify(instInfoRepository).physicalDeleteByInstId(INST_ID);
    }

    @Test
    @DisplayName("procInstId 为空白：跳过引擎运行判定与终止，关联表照常清理")
    void 引擎实例ID空白时跳过终止但照常清表() {
        givenInstanceExists();
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("  ");

        service.purgeInstance(INST_ID, "admin");

        verify(flowableEngineGateway, never()).isInstanceRunningInEngine(org.mockito.ArgumentMatchers.anyString());
        verify(flowableEngineGateway, never()).stopProcessInstance(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        verify(instCcRepository).deleteByInstId(INST_ID);
        verify(instInfoRepository).physicalDeleteByInstId(INST_ID);
    }

    @Test
    @DisplayName("引擎实例已结束：不终止，关联表照常清理（幂等分支）")
    void 引擎实例已结束时不终止但照常清表() {
        givenInstanceExists();
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        when(flowableEngineGateway.isInstanceRunningInEngine("proc-001")).thenReturn(false);

        service.purgeInstance(INST_ID, "admin");

        verify(flowableEngineGateway, never()).stopProcessInstance(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        verify(instCcRepository).deleteByInstId(INST_ID);
        verify(instInfoRepository).physicalDeleteByInstId(INST_ID);
    }

    @Test
    @DisplayName("引擎终止失败：异常上抛，任何关联表都不得开始删除（事务回滚前提）")
    void 引擎终止失败时不清任何表() {
        givenInstanceExists();
        givenEngineRunning();
        org.mockito.Mockito.doThrow(new RuntimeException("引擎删除失败"))
                .when(flowableEngineGateway).stopProcessInstance("proc-001", "thorough-delete");

        assertThatThrownBy(() -> service.purgeInstance(INST_ID, "admin"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("引擎删除失败");

        verifyNoInteractions(instCcRepository, procOpinionRepository, attachmentRepository, stepInstanceRepository,
                stepSignUserRepository, tempSignUserRepository, forwardRecordRepository, historicTaskRepository,
                wfSubscribeRepository, wfSubscribeNotifyRepository, instRelatedDataRepository,
                instinfoUeditorStampRepository, instHoldUpRepository, instBackRepository, wfUrgeRecordRepository);
        verify(instInfoRepository, never()).physicalDeleteByInstId(INST_ID);
    }

}