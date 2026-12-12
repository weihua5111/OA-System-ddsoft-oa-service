package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.UrgeProcessDTO;
import org.flowengine.workflow.application.workflow.dto.UrgeResultVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * WorkflowUrgeApplicationService 行为锁定（AD-002 第十批端口化先行）。
 *
 * <p>钉死迁移前行为：异常文案与校验顺序、待办人过滤口径（"null" 字面量/空白跳过）、
 * 默认催办文案只用于通知而记录保留原始 message、stepName 缺失时 String.valueOf 落
 * "null" 字面量、操作日志 11 参错位口径保持、日志失败吞掉不影响催办、
 * 催办记录字段集（delFlag=0、id/stepId/userIds 不设置）、VO 转换 ignore 集。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowUrgeApplicationService 行为锁定（第十批）")
@Tag("dev")
class WorkflowUrgeApplicationServiceBehaviorLockTest {

    @Mock
    private InstInfoRepository instInfoRepository;

    @Mock
    private InstUrgeRepository instUrgeRepository;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @Mock
    private NotificationApplicationService notificationApplicationService;

    @Mock
    private ProcessOperateLogService processOperateLogService;

    @InjectMocks
    private WorkflowUrgeApplicationService service;

    private static UrgeProcessDTO dto(String instId, String userId, String message) {
        UrgeProcessDTO dto = new UrgeProcessDTO();
        dto.setInstId(instId);
        dto.setUserId(userId);
        dto.setMessage(message);
        return dto;
    }

    private static InstInfo instInfo(String name) {
        InstInfo po = new InstInfo();
        po.setInstId("INST-1");
        po.setName(name);
        return po;
    }

    /** 引擎 getPendingTasksByInstanceId 的真实键集：taskId/taskName/assignee/createTime，无 stepName。 */
    private static Map<String, Object> pendingTask(String taskId, Object assignee) {
        Map<String, Object> task = new HashMap<>();
        task.put("taskId", taskId);
        task.put("taskName", "部门审批");
        task.put("assignee", assignee);
        task.put("createTime", LocalDateTime.of(2026, 12, 1, 9, 0));
        return task;
    }

    @Test
    @DisplayName("催办全部：实例不存在抛业务异常，文案逐字，不触达引擎")
    void 催办全部实例不存在抛异常() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.workFlowInstUrge(dto("INST-1", null, null), "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在: INST-1");

        verifyNoInteractions(flowableEngineGateway, instUrgeRepository, notificationApplicationService);
    }

    @Test
    @DisplayName("催办全部：无待办任务返回零计数提示，不写通知/记录/操作日志")
    void 催办全部无待办返回提示() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceId("INST-1")).thenReturn(null);

        UrgeResultVO result = service.workFlowInstUrge(dto("INST-1", null, null), "1001");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getUrgeCount()).isZero();
        assertThat(result.getMessage()).isEqualTo("当前没有待办任务");
        assertThat(result.getTargets()).isEmpty();
        verifyNoInteractions(instUrgeRepository, notificationApplicationService, processOperateLogService);
    }

    @Test
    @DisplayName("催办全部：正常催办——默认文案只用于通知，记录保留原始 null message，操作日志 11 参口径保持")
    void 催办全部正常路径字段集与操作日志() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceId("INST-1"))
                .thenReturn(List.of(pendingTask("TASK-1", "1001"), pendingTask("TASK-2", null)));

        UrgeResultVO result = service.workFlowInstUrge(dto("INST-1", null, null), "9001");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getUrgeCount()).isEqualTo(1);
        assertThat(result.getMessage()).isEqualTo("催办成功，已通知 1 个待办人");
        assertThat(result.getTargets()).hasSize(1);
        assertThat(result.getTargets().get(0).getUserId()).isEqualTo("1001");
        assertThat(result.getTargets().get(0).getUserName()).isNull();
        assertThat(result.getTargets().get(0).getTaskId()).isEqualTo("TASK-1");
        // 引擎 Map 无 stepName 键，String.valueOf(null) 落 "null" 字面量（存量口径保持）
        assertThat(result.getTargets().get(0).getStepName()).isEqualTo("null");

        verify(notificationApplicationService).sendNotification(eq("1001"),
                eq("流程催促提醒: 测试流程 - null"),
                eq("您有待办任务需要处理，请及时办理。"), eq("URGE"));

        ArgumentCaptor<InstUrge> captor = ArgumentCaptor.forClass(InstUrge.class);
        verify(instUrgeRepository).insert(captor.capture());
        InstUrge record = captor.getValue();
        assertThat(record.getInstId()).isEqualTo("INST-1");
        assertThat(record.getTaskId()).isEqualTo("TASK-1");
        assertThat(record.getStepName()).isEqualTo("null");
        assertThat(record.getFromUserId()).isEqualTo("9001");
        assertThat(record.getToUserId()).isEqualTo("1001");
        // 记录侧保留原始 dto.message（null），不套用通知默认文案
        assertThat(record.getMessage()).isNull();
        assertThat(record.getOperator()).isEqualTo("9001");
        assertThat(record.getUrgeTime()).isNotNull();
        assertThat(record.getCreateTime()).isNotNull();
        assertThat(record.getDelFlag()).isEqualTo(0);
        assertThat(record.getId()).isNull();
        assertThat(record.getStepId()).isNull();
        assertThat(record.getUserIds()).isNull();

        verify(processOperateLogService).addInstOperateLog(
                eq("INST-1"), isNull(), isNull(),
                eq("URGE"), eq("9001"), eq("9001"),
                eq("催办全部待办人（1 人）"),
                isNull(), isNull(), isNull(),
                eq("{\"urgeCount\":1,\"targets\":[\"1001\"]}"));
    }

    @Test
    @DisplayName("催办全部：空白/\"null\" 字面量办理人跳过，零计数仍写操作日志")
    void 催办全部空白办理人跳过() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceId("INST-1"))
                .thenReturn(List.of(pendingTask("T1", ""), pendingTask("T2", "  "), pendingTask("T3", "null")));

        UrgeResultVO result = service.workFlowInstUrge(dto("INST-1", null, "请尽快"), "9001");

        assertThat(result.getUrgeCount()).isZero();
        assertThat(result.getMessage()).isEqualTo("催办成功，已通知 0 个待办人");
        assertThat(result.getTargets()).isEmpty();
        verifyNoInteractions(notificationApplicationService, instUrgeRepository);
        verify(processOperateLogService).addInstOperateLog(
                eq("INST-1"), isNull(), isNull(),
                eq("URGE"), eq("9001"), eq("9001"),
                eq("催办全部待办人（0 人）"),
                eq("请尽快"), isNull(), isNull(),
                eq("{\"urgeCount\":0,\"targets\":[]}"));
    }

    @Test
    @DisplayName("催办全部：自定义消息逐字透传通知/记录/操作日志")
    void 催办全部自定义消息透传() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceId("INST-1"))
                .thenReturn(List.of(pendingTask("TASK-1", "1001")));

        service.workFlowInstUrge(dto("INST-1", null, "请尽快处理"), "9001");

        verify(notificationApplicationService).sendNotification("1001", "流程催促提醒: 测试流程 - null", "请尽快处理", "URGE");
        ArgumentCaptor<InstUrge> captor = ArgumentCaptor.forClass(InstUrge.class);
        verify(instUrgeRepository).insert(captor.capture());
        assertThat(captor.getValue().getMessage()).isEqualTo("请尽快处理");
        verify(processOperateLogService).addInstOperateLog(
                eq("INST-1"), isNull(), isNull(),
                eq("URGE"), eq("9001"), eq("9001"),
                eq("催办全部待办人（1 人）"),
                eq("请尽快处理"), isNull(), isNull(),
                eq("{\"urgeCount\":1,\"targets\":[\"1001\"]}"));
    }

    @Test
    @DisplayName("催办全部：操作日志写入失败吞掉不影响催办结果")
    void 催办全部日志失败不影响催办() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceId("INST-1"))
                .thenReturn(List.of(pendingTask("TASK-1", "1001")));
        doThrow(new RuntimeException("log down")).when(processOperateLogService).addInstOperateLog(
                anyString(), any(), any(), anyString(), anyString(), anyString(),
                anyString(), any(), any(), any(), anyString());

        UrgeResultVO result = service.workFlowInstUrge(dto("INST-1", null, null), "9001");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getUrgeCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("催办全部：通知标题二次查实例为 null 时兜底「流程」")
    void 催办全部通知标题兜底() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")), Optional.empty());
        when(flowableEngineGateway.getPendingTasksByInstanceId("INST-1"))
                .thenReturn(List.of(pendingTask("TASK-1", "1001")));

        service.workFlowInstUrge(dto("INST-1", null, null), "9001");

        verify(notificationApplicationService).sendNotification("1001", "流程催促提醒: 流程 - null",
                "您有待办任务需要处理，请及时办理。", "URGE");
    }

    @Test
    @DisplayName("单独催办：被催办人ID为空先抛异常，文案逐字，不查实例")
    void 单独催办空用户先抛异常() {
        assertThatThrownBy(() -> service.workFlowSingleUserUrge(dto("INST-1", null, null), "9001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("被催办人ID不能为空");
        assertThatThrownBy(() -> service.workFlowSingleUserUrge(dto("INST-1", "  ", null), "9001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("被催办人ID不能为空");

        verifyNoInteractions(instInfoRepository, flowableEngineGateway);
    }

    @Test
    @DisplayName("单独催办：实例不存在抛业务异常，文案逐字")
    void 单独催办实例不存在抛异常() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.workFlowSingleUserUrge(dto("INST-1", "1001", null), "9001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在: INST-1");
    }

    @Test
    @DisplayName("单独催办：该用户无待办返回提示，不写通知/记录/日志")
    void 单独催办无待办返回提示() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceAndUser("INST-1", "1001")).thenReturn(List.of());

        UrgeResultVO result = service.workFlowSingleUserUrge(dto("INST-1", "1001", null), "9001");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getUrgeCount()).isZero();
        assertThat(result.getMessage()).isEqualTo("该用户没有待办任务");
        assertThat(result.getTargets()).isEmpty();
        verifyNoInteractions(instUrgeRepository, notificationApplicationService, processOperateLogService);
    }

    @Test
    @DisplayName("单独催办：多任务逐条通知记录，操作日志 URGE_SINGLE 口径保持")
    void 单独催办正常路径() {
        when(instInfoRepository.findByInstId("INST-1")).thenReturn(Optional.of(instInfo("测试流程")));
        when(flowableEngineGateway.getPendingTasksByInstanceAndUser("INST-1", "1001"))
                .thenReturn(List.of(pendingTask("TASK-1", "1001"), pendingTask("TASK-2", "1001")));

        UrgeResultVO result = service.workFlowSingleUserUrge(dto("INST-1", "1001", "抓紧"), "9001");

        assertThat(result.getUrgeCount()).isEqualTo(2);
        assertThat(result.getMessage()).isEqualTo("催办成功，已通知用户");
        assertThat(result.getTargets()).hasSize(2);
        assertThat(result.getTargets().get(0).getUserId()).isEqualTo("1001");
        assertThat(result.getTargets().get(1).getTaskId()).isEqualTo("TASK-2");

        verify(notificationApplicationService, org.mockito.Mockito.times(2))
                .sendNotification("1001", "流程催促提醒: 测试流程 - null", "抓紧", "URGE");
        verify(instUrgeRepository, org.mockito.Mockito.times(2)).insert(any(InstUrge.class));
        verify(processOperateLogService).addInstOperateLog(
                eq("INST-1"), isNull(), isNull(),
                eq("URGE_SINGLE"), eq("9001"), eq("9001"),
                eq("单独催办用户：1001"),
                eq("抓紧"), isNull(), isNull(),
                eq("{\"targetUser\":\"1001\",\"taskCount\":2}"));
    }

    @Test
    @DisplayName("查询催促记录：VO 转换 ignore 集保持（urgeId/procId/urgeUserId 等恒 null）")
    void 查询催促记录VO转换() {
        InstUrge po = new InstUrge();
        po.setId(7L);
        po.setInstId("INST-1");
        po.setStepId("S1");
        po.setMessage("请尽快");
        po.setUrgeTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setDelFlag(0);
        when(instUrgeRepository.findByInstId("INST-1")).thenReturn(List.of(po));

        List<InstUrgeVO> vos = service.getUrgeRecords("INST-1");

        assertThat(vos).hasSize(1);
        InstUrgeVO vo = vos.get(0);
        assertThat(vo.getId()).isEqualTo(7L);
        assertThat(vo.getInstId()).isEqualTo("INST-1");
        assertThat(vo.getStepId()).isEqualTo("S1");
        assertThat(vo.getMessage()).isEqualTo("请尽快");
        assertThat(vo.getUrgeTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
        assertThat(vo.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(vo.getDelFlag()).isEqualTo(0);
        assertThat(vo.getUrgeId()).isNull();
        assertThat(vo.getProcId()).isNull();
        assertThat(vo.getUrgeUserId()).isNull();
        assertThat(vo.getUrgeUserName()).isNull();
        assertThat(vo.getTargetUserId()).isNull();
        assertThat(vo.getTargetUserName()).isNull();
    }

    @Test
    @DisplayName("统计被催次数：原样透传 Mapper 返回值")
    void 统计被催次数透传() {
        when(instUrgeRepository.countByToUserId("1001")).thenReturn(5);

        assertThat(service.countUserUrges("1001")).isEqualTo(5);
    }
}