package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.event.InstanceStartedEvent;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessInstanceLifecycleService} 行为锁定测试（AD-002 第十三批端口化前置）。
 *
 * <p>锁定面：start 的 procKey 三输入折算（显式 key／旧格式冒号前缀／模型数字 ID 反查）、
 * 最新部署行规范化（procId/modelid/version）、未部署纯数字 procId 拦截、引擎启动失败与
 * 首步初始化失败的异常文案与收窄语义（isContractFailure 分支）、流水号键（模型主键否则 modelId）、
 * suspend/activate 的 hold_up_status 独立列语义、terminate/stop 的引擎前置终止与快照顺序、
 * cancel/restart/deleteProcessInst/restoreProcessInst 的校验顺序与异常文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessInstanceLifecycleService 行为锁定")
@Tag("dev")
class ProcessInstanceLifecycleServiceBehaviorLockTest {

    private static final String USER = "1001";

    @Mock
    private ProcessInstanceRepository processInstanceRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;
    @Mock
    private WorkflowStartStepApplicationService workflowStartStepApplicationService;
    @Mock
    private ProcessOperateLogService processOperateLogService;
    @Mock
    private ProcessInstanceSnapshotService processInstanceSnapshotService;
    @Mock
    private WorkflowModelRepository workflowModelRepository;
    @Mock
    private ProcInfoRepository procInfoRepository;
    @Mock
    private WorkNameEvaluationService workNameEvaluationService;
    @Mock
    private SerialNumberApplicationService serialNumberApplicationService;

    private ProcessInstanceLifecycleService service;

    private ProcessInstanceLifecycleService service() {
        if (service == null) {
            service = new ProcessInstanceLifecycleService(processInstanceRepository,
                    flowableEngineGateway, applicationEventPublisher,
                    workflowStartStepApplicationService, processOperateLogService,
                    processInstanceSnapshotService, workflowModelRepository, procInfoRepository,
                    workNameEvaluationService, serialNumberApplicationService);
        }
        return service;
    }

    private static ProcessInstanceCreateDTO dto(String procKey, String procId) {
        ProcessInstanceCreateDTO d = new ProcessInstanceCreateDTO();
        d.setProcKey(procKey);
        d.setProcId(procId);
        d.setTitle("请假申请");
        d.setBusinessKey("bk-1");
        d.setBusinessType("oa");
        return d;
    }

    private static ProcessInstance instance(String status, Integer holdUp, Integer deleteStatus) {
        return ProcessInstance.builder()
                .id("inst-1")
                .status(status)
                .holdUpStatus(holdUp)
                .deleteStatus(deleteStatus)
                .build();
    }

    // ==================== start ====================

    @Test
    @DisplayName("procKey 与 procId 均缺失：抛「缺少流程定义Key（procKey），无法发起流程」，不触库")
    void 启动缺流程Key拦截() {
        assertThatThrownBy(() -> service().start(dto(null, null), USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("缺少流程定义Key（procKey），无法发起流程");
        verifyNoInteractions(processInstanceRepository, procInfoRepository, workflowModelRepository);
    }

    @Test
    @DisplayName("只传旧格式 procId：取冒号前缀作 procKey；无部署行且非纯数字时 procId 原样落库")
    void 旧格式procId折算key并原样落库() {
        when(procInfoRepository.findLatestByKey("leave")).thenReturn(null);
        when(workflowModelRepository.findByModelKey("leave")).thenReturn(Optional.empty());
        when(serialNumberApplicationService.generateSerialNumber(isNull(), anyString())).thenReturn("SN-1");
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenAnswer(inv -> inv.getArgument(0));
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(WorkflowStartStepApplicationService.StartStepResult.notWritten());

        ProcessInstanceVO vo = service().start(dto(null, "leave:3:dep9"), USER);

        ArgumentCaptor<ProcessInstance> saved = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository).save(saved.capture());
        ProcessInstance s = saved.getValue();
        assertThat(s.getProcKey()).isEqualTo("leave");
        assertThat(s.getProcId()).isEqualTo("leave:3:dep9");
        assertThat(s.getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
        assertThat(s.getSn()).isEqualTo("SN-1");
        assertThat(s.getUrgency()).isEqualTo("general");
        assertThat(s.getDeleteStatus()).isZero();
        // 版本回退 ProcIdVersionResolver 解析「key:version:deployment」
        ArgumentCaptor<StartStepInitContext> ctx = ArgumentCaptor.forClass(StartStepInitContext.class);
        verify(workflowStartStepApplicationService).initStartStep(ctx.capture());
        assertThat(ctx.getValue().getProcVersion()).isEqualTo(3);
        assertThat(ctx.getValue().getStartMode()).isEqualTo(StartMode.MANUAL_START);
        assertThat(ctx.getValue().getTriggerScene()).isEqualTo(TriggerScene.FRONTEND_BUTTON);
        assertThat(vo.getProcId()).isEqualTo("leave:3:dep9");
        assertThat(vo.getProcKey()).isEqualTo("leave");
        assertThat(vo.getStatus()).isEqualTo(1);
        verify(flowableEngineGateway).startProcessInstance(eq("leave"), anyString(), anyMap());
    }

    @Test
    @DisplayName("模型数字ID反查 model_key；部署行规范化 procId/modelid/version；流水号键取模型主键")
    void 模型ID反查并按部署行规范化() {
        WorkflowModel byId = new WorkflowModel();
        byId.setModelKey("expense");
        when(workflowModelRepository.findById(2084543768862633985L)).thenReturn(Optional.of(byId));
        ProcInfo latest = new ProcInfo();
        latest.setProcId("expense:2:dep7");
        latest.setModelid("55");
        latest.setVersion(2);
        when(procInfoRepository.findLatestByKey("expense")).thenReturn(latest);
        WorkflowModel serialModel = new WorkflowModel();
        serialModel.setId(77L);
        when(workflowModelRepository.findByModelKey("expense")).thenReturn(Optional.of(serialModel));
        when(serialNumberApplicationService.generateSerialNumber(eq("77"), anyString())).thenReturn("SN-77");
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenAnswer(inv -> inv.getArgument(0));
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(WorkflowStartStepApplicationService.StartStepResult
                        .written(Set.of("u2", USER)));

        service().start(dto(null, "2084543768862633985"), USER);

        ArgumentCaptor<ProcessInstance> saved = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository).save(saved.capture());
        assertThat(saved.getValue().getProcId()).isEqualTo("expense:2:dep7");
        assertThat(saved.getValue().getSn()).isEqualTo("SN-77");
        ArgumentCaptor<StartStepInitContext> ctx = ArgumentCaptor.forClass(StartStepInitContext.class);
        verify(workflowStartStepApplicationService).initStartStep(ctx.capture());
        assertThat(ctx.getValue().getProcVersion()).isEqualTo(2);
        assertThat(ctx.getValue().getModelId()).isEqualTo("55");
        ArgumentCaptor<InstanceStartedEvent> evt = ArgumentCaptor.forClass(InstanceStartedEvent.class);
        verify(applicationEventPublisher).publishEvent(evt.capture());
        assertThat(evt.getValue().getAssigneeUsers()).containsExactlyInAnyOrder("u2", USER);
    }

    @Test
    @DisplayName("纯数字 procId 且查无部署行：抛「流程尚未部署，无法发起：{key}」")
    void 未部署数字procId拦截() {
        WorkflowModel byId = new WorkflowModel();
        byId.setModelKey("leave2");
        when(workflowModelRepository.findById(123L)).thenReturn(Optional.of(byId));
        when(procInfoRepository.findLatestByKey("leave2")).thenReturn(null);

        assertThatThrownBy(() -> service().start(dto(null, "123"), USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程尚未部署，无法发起：leave2");
        verifyNoInteractions(processInstanceRepository);
    }

    @Test
    @DisplayName("Flowable 启动失败：抛「流程实例启动失败: {原因}」")
    void 引擎启动失败文案() {
        when(procInfoRepository.findLatestByKey("leave")).thenReturn(null);
        when(workflowModelRepository.findByModelKey("leave")).thenReturn(Optional.empty());
        when(serialNumberApplicationService.generateSerialNumber(any(), anyString())).thenReturn("SN-1");
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new IllegalStateException("boom")).when(flowableEngineGateway)
                .startProcessInstance(anyString(), anyString(), anyMap());

        assertThatThrownBy(() -> service().start(dto("leave", null), USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例启动失败: boom");
    }

    @Test
    @DisplayName("首步初始化返回失败：抛「流程启动失败：{原因}」触发回滚")
    void 首步初始化失败必须回滚() {
        when(procInfoRepository.findLatestByKey("leave")).thenReturn(null);
        when(workflowModelRepository.findByModelKey("leave")).thenReturn(Optional.empty());
        when(serialNumberApplicationService.generateSerialNumber(any(), anyString())).thenReturn("SN-1");
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenAnswer(inv -> inv.getArgument(0));
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(WorkflowStartStepApplicationService.StartStepResult.failed("步骤配置缺失"));

        assertThatThrownBy(() -> service().start(dto("leave", null), USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程启动失败：步骤配置缺失");
    }

    @Test
    @DisplayName("首步初始化抛引擎侧异常：降级为仅发起人有待办并继续发布事件")
    void 首步异常降级兜底发起人() {
        when(procInfoRepository.findLatestByKey("leave")).thenReturn(null);
        when(workflowModelRepository.findByModelKey("leave")).thenReturn(Optional.empty());
        when(serialNumberApplicationService.generateSerialNumber(any(), anyString())).thenReturn("SN-1");
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenAnswer(inv -> inv.getArgument(0));
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenThrow(new IllegalStateException("引擎抖动"));

        service().start(dto("leave", null), USER);

        ArgumentCaptor<InstanceStartedEvent> evt = ArgumentCaptor.forClass(InstanceStartedEvent.class);
        verify(applicationEventPublisher).publishEvent(evt.capture());
        assertThat(evt.getValue().getAssigneeUsers()).containsExactly(USER);
    }

    // ==================== suspend / activate ====================

    @Test
    @DisplayName("挂起：instId 空白抛 IllegalArgumentException「流程实例ID为空」")
    void 挂起空ID拦截() {
        assertThatThrownBy(() -> service().suspend(" ", USER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID为空");
    }

    @Test
    @DisplayName("挂起：实例不存在抛「流程实例不存在」")
    void 挂起实例不存在() {
        when(processInstanceRepository.findById("inst-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().suspend("inst-1", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
    }

    @Test
    @DisplayName("挂起：已挂起/已删除分别抛对应文案，且都不碰引擎")
    void 挂起前置校验链() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 1, 0)));
        assertThatThrownBy(() -> service().suspend("inst-1", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例已挂起");

        when(processInstanceRepository.findById("inst-2"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 1)));
        assertThatThrownBy(() -> service().suspend("inst-2", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程已删除，无法挂起");
        verifyNoInteractions(flowableEngineGateway);
    }

    @Test
    @DisplayName("挂起：引擎侧要 procInstId（按 businessKey 反查）；引擎挂起失败降级告警仍落库 holdUpStatus=1")
    void 挂起折算procInstId并容错落库() {
        ProcessInstance ins = instance(ProcessInstance.STATUS_RUNNING, 0, 0);
        when(processInstanceRepository.findById("inst-1")).thenReturn(Optional.of(ins));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        doThrow(new IllegalStateException("引擎不可用")).when(flowableEngineGateway).suspendProcessInstance("engine-9");

        service().suspend("inst-1", USER);

        verify(flowableEngineGateway).suspendProcessInstance("engine-9");
        ArgumentCaptor<ProcessInstance> updated = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository).update(updated.capture());
        assertThat(updated.getValue().getHoldUpStatus()).isOne();
        assertThat(updated.getValue().getUpdateTime()).isNotNull();
        assertThat(updated.getValue().getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
    }

    @Test
    @DisplayName("挂起：businessKey 反查为空时按原 instId 继续")
    void 挂起反查空回退原值() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn(" ");

        service().suspend("inst-1", USER);

        verify(flowableEngineGateway).suspendProcessInstance("inst-1");
    }

    @Test
    @DisplayName("挂起：反查引擎实例ID抛异常 → 「查询流程运行状态失败: {原因}」")
    void 挂起反查异常上抛() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1"))
                .thenThrow(new IllegalStateException("query down"));
        assertThatThrownBy(() -> service().suspend("inst-1", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("查询流程运行状态失败: query down");
    }

    @Test
    @DisplayName("激活：已删除拦截「流程已删除，无法激活，请先恢复流程」；成功只清 holdUpStatus 不动 status")
    void 激活语义() {
        when(processInstanceRepository.findById("inst-2"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 1, 1)));
        assertThatThrownBy(() -> service().activate("inst-2", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程已删除，无法激活，请先恢复流程");

        ProcessInstance ins = instance(ProcessInstance.STATUS_RUNNING, 1, 0);
        when(processInstanceRepository.findById("inst-1")).thenReturn(Optional.of(ins));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");

        service().activate("inst-1", USER);

        verify(flowableEngineGateway).activateProcessInstance("engine-9");
        ArgumentCaptor<ProcessInstance> updated = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository).update(updated.capture());
        assertThat(updated.getValue().getHoldUpStatus()).isZero();
        assertThat(updated.getValue().getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
    }

    // ==================== terminate / stop / cancel ====================

    @Test
    @DisplayName("终止：实例不存在抛「流程实例不存在 {id}」")
    void 终止实例不存在() {
        when(processInstanceRepository.findById("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().terminate("x", null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");
    }

    @Test
    @DisplayName("终止：引擎运行态先停后写业务终态，快照在 update 之后冻结")
    void 终止引擎先行并顺序冻结快照() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 1, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        when(flowableEngineGateway.isInstanceRunningInEngine("engine-9")).thenReturn(true);

        service().terminate("inst-1", null);

        verify(flowableEngineGateway).stopProcessInstance("engine-9", "流程终止");
        ArgumentCaptor<ProcessInstance> updated = ArgumentCaptor.forClass(ProcessInstance.class);
        InOrder ordered = inOrder(processInstanceRepository, processInstanceSnapshotService);
        ordered.verify(processInstanceRepository).update(updated.capture());
        ordered.verify(processInstanceSnapshotService).persistEndSnapshot("inst-1");
        assertThat(updated.getValue().getStatus()).isEqualTo(ProcessInstance.STATUS_TERMINATED);
        assertThat(updated.getValue().getHoldUpStatus()).isZero();
        assertThat(updated.getValue().getEndTime()).isNotNull();
    }

    @Test
    @DisplayName("终止：引擎已结束时跳过引擎终止但业务终态照常写入")
    void 终止引擎已结束仍推进业务态() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        when(flowableEngineGateway.isInstanceRunningInEngine("engine-9")).thenReturn(false);

        service().terminate("inst-1", null);

        verify(flowableEngineGateway, never()).stopProcessInstance(anyString(), anyString());
        verify(processInstanceRepository).update(any(ProcessInstance.class));
    }

    @Test
    @DisplayName("终止：运行态查询失败抛「查询流程运行状态失败: x」；引擎终止失败抛「终止流程失败: x」")
    void 终止引擎异常文案() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        when(flowableEngineGateway.isInstanceRunningInEngine("engine-9"))
                .thenThrow(new IllegalStateException("q1"));
        assertThatThrownBy(() -> service().terminate("inst-1", null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("查询流程运行状态失败: q1");

        doReturn(true).when(flowableEngineGateway).isInstanceRunningInEngine("engine-9");
        doThrow(new IllegalStateException("d1")).when(flowableEngineGateway)
                .stopProcessInstance("engine-9", "流程终止");
        assertThatThrownBy(() -> service().terminate("inst-1", null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("终止流程失败: d1");
        verify(processInstanceRepository, never()).update(any());
    }

    @Test
    @DisplayName("取消：引擎删除按 procInstId；未完成实例取消置 CANCELLED 并冻结快照")
    void 取消流程链路() {
        ProcessInstance running = instance(ProcessInstance.STATUS_RUNNING, 0, 0);
        when(processInstanceRepository.findById("inst-1")).thenReturn(Optional.of(running));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");

        service().cancel("inst-1", "误发起", USER);

        verify(flowableEngineGateway).deleteProcessInstance("engine-9", "误发起");
        InOrder ordered = inOrder(processInstanceRepository, processInstanceSnapshotService);
        ordered.verify(processInstanceRepository).update(running);
        ordered.verify(processInstanceSnapshotService).persistEndSnapshot("inst-1");
        assertThat(running.getStatus()).isEqualTo(ProcessInstance.STATUS_CANCELLED);
        assertThat(running.getCancelReason()).isEqualTo("误发起");
    }

    @Test
    @DisplayName("停止：instId 空白拦截；reason 空白时引擎原因取「流程终止」，非空原样透传")
    void 停止流程原因兜底() {
        assertThatThrownBy(() -> service().stopProcessInst(null, null, "r", USER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID为空");

        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        when(flowableEngineGateway.isInstanceRunningInEngine("engine-9")).thenReturn(true);

        service().stopProcessInst("inst-1", "s1", "  ", USER);
        verify(flowableEngineGateway).stopProcessInstance("engine-9", "流程终止");

        service().stopProcessInst("inst-1", "s1", "违规办结", USER);
        verify(flowableEngineGateway).stopProcessInstance("engine-9", "违规办结");
        ArgumentCaptor<ProcessInstance> updated = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository, org.mockito.Mockito.times(2)).update(updated.capture());
        assertThat(updated.getAllValues().get(1).getStatus()).isEqualTo(ProcessInstance.STATUS_TERMINATED);
        assertThat(updated.getAllValues().get(1).getHoldUpStatus()).isZero();
        verify(processInstanceSnapshotService, org.mockito.Mockito.times(2)).persistEndSnapshot("inst-1");
    }

    // ==================== restart / deleteLogic / delete / restore ====================

    @Test
    @DisplayName("重启：非终止态拦截「当前流程实例状态不是已终止，无法重启」；数字串 9 同样识别")
    void 重启状态判定兼容数字串() {
        assertThatThrownBy(() -> service().restart(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID为空");

        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        assertThatThrownBy(() -> service().restart("inst-1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("当前流程实例状态不是已终止，无法重启");

        ProcessInstance terminated = instance("9", 1, 0);
        when(processInstanceRepository.findById("inst-2")).thenReturn(Optional.of(terminated));
        service().restart("inst-2");
        ArgumentCaptor<ProcessInstance> updated = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository).update(updated.capture());
        assertThat(updated.getValue().getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
        assertThat(updated.getValue().getHoldUpStatus()).isZero();
        assertThat(updated.getValue().getEndTime()).isNull();
    }

    @Test
    @DisplayName("deleteLogic 兼容接口：委托逻辑删除链路（反查 procInstId + 挂起引擎 + deleteStatus=1）")
    void 逻辑删除委托统一链路() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        when(flowableEngineGateway.isInstanceRunningInEngine("engine-9")).thenReturn(true);

        service().deleteLogic("inst-1");

        verify(flowableEngineGateway).suspendProcessInstance("engine-9");
        ArgumentCaptor<ProcessInstance> updated = ArgumentCaptor.forClass(ProcessInstance.class);
        verify(processInstanceRepository).update(updated.capture());
        assertThat(updated.getValue().getDeleteStatus()).isOne();
    }

    @Test
    @DisplayName("逻辑删除：引擎挂起失败不阻断删除标记；落库异常转「删除流程实例失败」")
    void 逻辑删除容错与转译() {
        when(processInstanceRepository.findById("inst-1"))
                .thenReturn(Optional.of(instance(ProcessInstance.STATUS_RUNNING, 0, 0)));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("engine-9");
        when(flowableEngineGateway.isInstanceRunningInEngine("engine-9"))
                .thenThrow(new IllegalStateException("engine down"));

        service().deleteProcessInst("inst-1", "清理", USER);
        verify(processInstanceRepository).update(any(ProcessInstance.class));

        doThrow(new IllegalStateException("db down")).when(processInstanceRepository).update(any());
        assertThatThrownBy(() -> service().deleteProcessInst("inst-1", "清理", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("删除流程实例失败");
    }

    @Test
    @DisplayName("恢复：不存在与未删除共用文案「流程实例不存在或未删除」；成功后 deleteStatus=0 并激活引擎（引擎失败仅告警）")
    void 恢复流程语义() {
        assertThatThrownBy(() -> service().restoreProcessInst(" ", USER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID为空");

        when(processInstanceRepository.findById("inst-x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().restoreProcessInst("inst-x", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在或未删除");

        ProcessInstance notDeleted = instance(ProcessInstance.STATUS_RUNNING, 0, 0);
        when(processInstanceRepository.findById("inst-1")).thenReturn(Optional.of(notDeleted));
        assertThatThrownBy(() -> service().restoreProcessInst("inst-1", USER))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在或未删除");

        ProcessInstance deleted = instance(ProcessInstance.STATUS_RUNNING, 0, 1);
        when(processInstanceRepository.findById("inst-2")).thenReturn(Optional.of(deleted));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-2")).thenReturn("engine-9");
        doThrow(new IllegalStateException("no-op")).when(flowableEngineGateway).activateProcessInstance("engine-9");

        service().restoreProcessInst("inst-2", USER);

        assertThat(deleted.getDeleteStatus()).isZero();
        verify(processInstanceRepository).update(deleted);
    }
}
