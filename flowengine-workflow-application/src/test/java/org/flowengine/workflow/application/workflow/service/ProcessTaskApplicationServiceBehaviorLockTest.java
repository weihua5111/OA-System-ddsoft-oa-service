package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessTaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskVO;
import org.flowengine.workflow.application.workflow.vo.ProcOpinionVO;
import org.flowengine.workflow.application.workflow.vo.ProcTaskVO;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.opinion.ProcOpinion;
import org.flowengine.workflow.domain.model.task.ProcTask;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.ProcTaskRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * ProcessTaskApplicationService 行为锁定（AD-002 第十批端口化先行）。
 *
 * <p>钉死迁移前行为：分页 Wrapper 可选条件/恒等 delFlag=0/create_time 倒序、
 * Page 参数口径、任务不存在与 delFlag==1 的异常文案（含尾部空格）、
 * 签收/完成的引擎调用顺序与意见字段集、五种操作分派与不支持类型文案、
 * 意见查询走领域脱敏口径。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessTaskApplicationService 行为锁定（第十批）")
@Tag("dev")
class ProcessTaskApplicationServiceBehaviorLockTest {

    @Mock
    private ProcTaskRepository procTaskRepository;

    @Mock
    private ProcOpinionRepository procOpinionRepository;

    @Mock
    private OpinionApplicationService opinionApplicationService;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @InjectMocks
    private ProcessTaskApplicationService service;

    private static ProcTask taskPo(String taskId) {
        ProcTask po = new ProcTask();
        po.setId(1L);
        po.setTaskId(taskId);
        po.setTaskName("部门审批");
        po.setProcInstId("INST-1");
        po.setAssignee("1001");
        po.setStatus(0);
        po.setBusinessKey("BK-1");
        po.setBusinessType("BT-1");
        po.setPriority("5");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setDelFlag(0);
        return po;
    }

    private static ProcessTaskActionDTO action(String actionType) {
        ProcessTaskActionDTO dto = new ProcessTaskActionDTO();
        dto.setTaskId("TASK-1");
        dto.setActionType(actionType);
        dto.setOpinion("同意");
        return dto;
    }

    // ==================== queryPage ====================

    @Test
    @DisplayName("分页：五个过滤值与页码原样透传端口（Wrapper/Page 口径由适配器钉死），VO ignore 集保持")
    void 分页全条件() {
        ProcessTaskQueryDTO query = new ProcessTaskQueryDTO();
        query.setAssignee("1001");
        query.setStatus(1);
        query.setProcDefKey("PK");
        query.setProcInstId("INST-1");
        query.setBusinessKey("BK-1");
        query.setPageNum(2);
        query.setPageSize(10);
        when(procTaskRepository.findPage("1001", 1, "PK", "INST-1", "BK-1", 2, 10))
                .thenReturn(List.of(taskPo("TASK-1")));

        List<ProcTaskVO> vos = service.queryPage(query);

        verify(procTaskRepository).findPage("1001", 1, "PK", "INST-1", "BK-1", 2, 10);

        assertThat(vos).hasSize(1);
        ProcTaskVO vo = vos.get(0);
        assertThat(vo.getId()).isEqualTo(1L);
        assertThat(vo.getTaskId()).isEqualTo("TASK-1");
        assertThat(vo.getTaskName()).isEqualTo("部门审批");
        assertThat(vo.getAssignee()).isEqualTo("1001");
        assertThat(vo.getPriority()).isEqualTo(5);
        assertThat(vo.getDelFlag()).isEqualTo(0);
        assertThat(vo.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        // ignore 集保持
        assertThat(vo.getInstId()).isNull();
        assertThat(vo.getProcId()).isNull();
        assertThat(vo.getProcKey()).isNull();
        assertThat(vo.getStepId()).isNull();
        assertThat(vo.getStepName()).isNull();
        assertThat(vo.getAssigneeName()).isNull();
        assertThat(vo.getStartTime()).isNull();
        assertThat(vo.getTaskStatus()).isNull();
        assertThat(vo.getDelegationStatus()).isNull();
        assertThat(vo.getDescription()).isNull();
    }

    @Test
    @DisplayName("分页：空白条件原样透传（是否追加由适配器口径决定），缺省页码 1/20")
    void 分页空条件() {
        ProcessTaskQueryDTO query = new ProcessTaskQueryDTO();
        query.setAssignee("  ");
        when(procTaskRepository.findPage("  ", null, null, null, null, 1, 20)).thenReturn(List.of());

        service.queryPage(query);

        verify(procTaskRepository).findPage("  ", null, null, null, null, 1, 20);
    }

    // ==================== getTodoTasks / getByTaskId ====================

    @Test
    @DisplayName("待办查询：委托 selectTodoByAssignee 并走 VO 转换")
    void 待办查询委托() {
        when(procTaskRepository.findTodoByAssignee("1001")).thenReturn(List.of(taskPo("TASK-1")));

        List<ProcTaskVO> vos = service.getTodoTasks("1001");

        assertThat(vos).hasSize(1);
        assertThat(vos.get(0).getTaskId()).isEqualTo("TASK-1");
    }

    @Test
    @DisplayName("任务详情：不存在抛异常，文案逐字（含尾部空格+taskId）")
    void 任务详情不存在() {
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(null);

        assertThatThrownBy(() -> service.getByTaskId("TASK-1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在 TASK-1");
    }

    @Test
    @DisplayName("任务详情：delFlag==1 视同不存在；delFlag 为 null 时拆箱 NPE（存量口径保持）")
    void 任务详情删除标志口径() {
        ProcTask deleted = taskPo("TASK-1");
        deleted.setDelFlag(1);
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(deleted);
        assertThatThrownBy(() -> service.getByTaskId("TASK-1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在 TASK-1");

        ProcTask nullFlag = taskPo("TASK-2");
        nullFlag.setDelFlag(null);
        when(procTaskRepository.findByTaskId("TASK-2")).thenReturn(nullFlag);
        assertThatThrownBy(() -> service.getByTaskId("TASK-2"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("任务详情：正常返回 VO")
    void 任务详情正常() {
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(taskPo("TASK-1"));

        ProcTaskVO vo = service.getByTaskId("TASK-1");

        assertThat(vo.getTaskId()).isEqualTo("TASK-1");
        assertThat(vo.getTaskName()).isEqualTo("部门审批");
    }

    // ==================== claim ====================

    @Test
    @DisplayName("签收：任务不存在抛异常（无 taskId 后缀），不触达引擎")
    void 签收任务不存在() {
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(null);

        assertThatThrownBy(() -> service.claim("TASK-1", "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在");
        verifyNoInteractions(flowableEngineGateway);
    }

    @Test
    @DisplayName("签收：先引擎签收再回写 assignee/status=1，整行读改写其余字段不动")
    void 签收成功顺序与字段() {
        ProcTask po = taskPo("TASK-1");
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(po);

        service.claim("TASK-1", "2002");

        InOrder order = inOrder(flowableEngineGateway, procTaskRepository);
        order.verify(flowableEngineGateway).claimTask("TASK-1", "2002");
        ArgumentCaptor<ProcTask> captor = ArgumentCaptor.forClass(ProcTask.class);
        order.verify(procTaskRepository).updateById(captor.capture());
        assertThat(captor.getValue().getAssignee()).isEqualTo("2002");
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
        assertThat(captor.getValue().getTaskName()).isEqualTo("部门审批");
        assertThat(captor.getValue().getBusinessKey()).isEqualTo("BK-1");
        assertThat(captor.getValue().getEndTime()).isNull();
    }

    // ==================== complete ====================

    @Test
    @DisplayName("完成：approve 分派 completeTask，意见字段集逐字，任务置 status=2+endTime")
    void 完成approve字段集与顺序() {
        ProcTask po = taskPo("TASK-1");
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(po);
        ProcessTaskActionDTO dto = action("approve");
        Map<String, Object> variables = Map.of("k", "v");
        dto.setVariables(variables);

        service.complete(dto, "1001");

        InOrder order = inOrder(flowableEngineGateway, procOpinionRepository, procTaskRepository);
        order.verify(flowableEngineGateway).completeTask("TASK-1", variables);
        ArgumentCaptor<ProcOpinion> opinionCaptor = ArgumentCaptor.forClass(ProcOpinion.class);
        order.verify(procOpinionRepository).insert(opinionCaptor.capture());
        ProcOpinion opinion = opinionCaptor.getValue();
        assertThat(opinion.getInstId()).isEqualTo("INST-1");
        assertThat(opinion.getTaskId()).isEqualTo("TASK-1");
        assertThat(opinion.getApprover()).isEqualTo("1001");
        assertThat(opinion.getOpinion()).isEqualTo("同意");
        assertThat(opinion.getResult()).isEqualTo("approve");
        assertThat(opinion.getApproveTime()).isNotNull();
        assertThat(opinion.getBusinessKey()).isEqualTo("BK-1");
        assertThat(opinion.getBusinessType()).isEqualTo("BT-1");
        assertThat(opinion.getCreateTime()).isNotNull();
        assertThat(opinion.getId()).isNull();
        assertThat(opinion.getStepId()).isNull();
        assertThat(opinion.getUserId()).isNull();

        ArgumentCaptor<ProcTask> taskCaptor = ArgumentCaptor.forClass(ProcTask.class);
        order.verify(procTaskRepository).updateById(taskCaptor.capture());
        assertThat(taskCaptor.getValue().getStatus()).isEqualTo(2);
        assertThat(taskCaptor.getValue().getEndTime()).isNotNull();
        assertThat(taskCaptor.getValue().getAssignee()).isEqualTo("1001");
    }

    @Test
    @DisplayName("完成：reject 参数位保持（opinion, null），back/transfer/delegate 各自分派")
    void 完成其余分派() {
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(taskPo("TASK-1"));

        ProcessTaskActionDTO reject = action("reject");
        service.complete(reject, "1001");
        verify(flowableEngineGateway).rejectTask("TASK-1", "同意", null);

        ProcessTaskActionDTO back = action("back");
        back.setBackToTaskId("TASK-0");
        service.complete(back, "1001");
        verify(flowableEngineGateway).backTask("TASK-1", "TASK-0");

        ProcessTaskActionDTO transfer = action("transfer");
        transfer.setTransferTo("2002");
        service.complete(transfer, "1001");
        verify(flowableEngineGateway).transferTask("TASK-1", "2002");

        ProcessTaskActionDTO delegate = action("delegate");
        delegate.setDelegateTo("3003");
        service.complete(delegate, "1001");
        verify(flowableEngineGateway).delegateTask("TASK-1", "3003");
    }

    @Test
    @DisplayName("完成：不支持的操作类型抛异常，文案逐字，不写意见不改任务")
    void 完成不支持类型() {
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(taskPo("TASK-1"));

        assertThatThrownBy(() -> service.complete(action("unknown"), "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("不支持的操作类型: unknown");
        verifyNoInteractions(procOpinionRepository);
        verify(procTaskRepository, never()).updateById(any(ProcTask.class));
    }

    @Test
    @DisplayName("完成：任务不存在抛异常，不触达引擎")
    void 完成任务不存在() {
        when(procTaskRepository.findByTaskId("TASK-1")).thenReturn(null);

        assertThatThrownBy(() -> service.complete(action("approve"), "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在");
        verifyNoInteractions(flowableEngineGateway, procOpinionRepository);
    }

    // ==================== getOpinions ====================

    @Test
    @DisplayName("意见查询：带 stepId 走步骤口径，opinionType 走字符串代码、postTime=createTime")
    void 意见查询步骤口径() {
        Opinion opinion = new Opinion();
        opinion.setInstId("INST-1");
        opinion.setStepId("S1");
        opinion.setContent("同意");
        opinion.setOpinionTypeStr("approve");
        opinion.setCreateTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        when(opinionApplicationService.getOpinionsByInstIdAndStepId("INST-1", "S1")).thenReturn(List.of(opinion));

        List<ProcOpinionVO> vos = service.getOpinions("INST-1", "S1");

        assertThat(vos).hasSize(1);
        assertThat(vos.get(0).getOpinionType()).isEqualTo("approve");
        assertThat(vos.get(0).getPostTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
        assertThat(vos.get(0).getContent()).isEqualTo("同意");
        verify(opinionApplicationService, never()).getOpinionsByInstId(anyString());
    }

    @Test
    @DisplayName("意见查询：stepId 空白走实例口径")
    void 意见查询实例口径() {
        when(opinionApplicationService.getOpinionsByInstId("INST-1")).thenReturn(List.of());

        assertThat(service.getOpinions("INST-1", "  ")).isEmpty();
        verify(opinionApplicationService, never()).getOpinionsByInstIdAndStepId(anyString(), anyString());
    }
}