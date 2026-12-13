package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AppendFunStartFlowService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成
 * WorkflowModelRepository/ProcInfoRepository/StepSignUserRepository，断言逐字不动：
 * 未配置目标 → 「未配置要启动的业务流程」；数字 ID 反查模型失败/procKey 解析为空 →
 * 「无法解析流程定义Key: {target}」；key:version 截断；模式1 空人员走「首步配置→失败回退按钮操作人」；
 * 模式2 经办人(userType=2)优先、全空回退主办人(userType=1)、查询异常回退空列表；
 * 模式3 走最新流程定义解析首步人员、空回退操作人；启动变量必带外部启动标记；
 * 成功计数与明细文案「启动业务({example})：计划 N 份，成功 M 份，procKey=K」逐字；
 * 单份启动异常吞掉记失败并继续。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AppendFunStartFlowService 行为锁定")
@Tag("dev")
class AppendFunStartFlowServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String USER_ID = "1001";
    private static final String TRIGGER = "button";

    @Mock
    private ProcessInstanceApplicationService processInstanceApplicationService;
    @Mock
    private WorkflowStartStepApplicationService workflowStartStepApplicationService;
    @Mock
    private WorkflowModelMapper workflowModelMapper;
    @Mock
    private ProcInfoMapper procInfoMapper;
    @Mock
    private StepSignUserMapper stepSignUserMapper;
    @Mock
    private AppendFunExecutorService appendFunExecutorService;

    private AppendFunStartFlowService service;

    private AppendFunStartFlowService service() {
        if (service == null) {
            service = new AppendFunStartFlowService(processInstanceApplicationService,
                    workflowStartStepApplicationService, workflowModelMapper, procInfoMapper,
                    stepSignUserMapper, appendFunExecutorService);
        }
        return service;
    }

    private static Map<String, Object> config(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    private void recordCaptorAssert(String expectedDetail, boolean expectedSuccess) {
        ArgumentCaptor<String> detail = ArgumentCaptor.forClass(String.class);
        verify(appendFunExecutorService).recordResult(eq("startFlow"), eq(INST_ID), eq(STEP_ID),
                eq(USER_ID), eq(TRIGGER), eq(expectedSuccess), detail.capture());
        assertThat(detail.getValue()).isEqualTo(expectedDetail);
    }

    @Test
    @DisplayName("未配置目标流程：recordResult 失败文案逐字，不触库不启动")
    void 未配置目标直接失败() {
        service().start(config(), INST_ID, STEP_ID, USER_ID, TRIGGER);

        recordCaptorAssert("未配置要启动的业务流程", false);
        verifyNoInteractions(workflowModelMapper, procInfoMapper, stepSignUserMapper,
                processInstanceApplicationService);
    }

    @Test
    @DisplayName("数字ID反查不到模型：失败文案「无法解析流程定义Key: 123」")
    void 模型ID反查失败() {
        when(workflowModelMapper.selectById(123L)).thenReturn(null);

        service().start(config("value", "123"), INST_ID, STEP_ID, USER_ID, TRIGGER);

        recordCaptorAssert("无法解析流程定义Key: 123", false);
        verifyNoInteractions(processInstanceApplicationService);
    }

    @Test
    @DisplayName("数字ID反查异常被吞掉后按解析失败处理")
    void 模型ID反查异常按失败处理() {
        when(workflowModelMapper.selectById(123L)).thenThrow(new RuntimeException("db down"));

        assertThatCode(() -> service().start(config("value", "123"), INST_ID, STEP_ID, USER_ID, TRIGGER))
                .doesNotThrowAnyException();

        recordCaptorAssert("无法解析流程定义Key: 123", false);
    }

    @Test
    @DisplayName("key:version 形态截断为冒号前 procKey；key 无冒号原样")
    void key版本截断() {
        when(stepSignUserMapper.selectByInstIdAndStepId(INST_ID, "s2")).thenReturn(List.of());

        service().start(config("value", "leave:3:deploy1", "example", "2",
                "addStepId", "s2"), INST_ID, STEP_ID, USER_ID, TRIGGER);

        ArgumentCaptor<ProcessInstanceCreateDTO> dto =
                ArgumentCaptor.forClass(ProcessInstanceCreateDTO.class);
        verify(processInstanceApplicationService).start(dto.capture(), eq(USER_ID));
        assertThat(dto.getValue().getProcKey()).isEqualTo("leave");
    }

    @Test
    @DisplayName("模式1（默认）：不覆盖首步人员；启动失败时回退按钮操作人再启一次")
    void 模式一回退按钮操作人() {
        doThrow(new RuntimeException("start fail")).when(processInstanceApplicationService)
                .start(any(), eq(USER_ID));

        service().start(config("value", "leave"), INST_ID, STEP_ID, USER_ID, TRIGGER);

        ArgumentCaptor<ProcessInstanceCreateDTO> dto =
                ArgumentCaptor.forClass(ProcessInstanceCreateDTO.class);
        verify(processInstanceApplicationService, times(2)).start(dto.capture(), eq(USER_ID));
        // 第一次：不覆盖首步人员；第二次：回退为按钮操作人
        assertThat(dto.getAllValues().get(0).getVariables())
                .containsEntry(WorkflowStartStepApplicationService.APPEND_FUN_EXTERNAL_START_VAR, Boolean.TRUE)
                .doesNotContainKey(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR);
        assertThat(dto.getAllValues().get(1).getVariables())
                .containsEntry(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR, USER_ID);
        recordCaptorAssert("启动业务(1)：计划 1 份，成功 0 份，procKey=leave", false);
    }

    @Test
    @DisplayName("模式1 标题取 flowName，缺省用 procKey；flowParams 列表形态转流程变量")
    void 模式一标题与变量() {
        service().start(config("value", "leave", "flowName", "出差申请",
                        "flowParams", List.of(Map.of("key", "k1", "value", "v1"),
                                Map.of("name", "k2", "value", "v2"),
                                Map.of("key", " ", "value", "x"))),
                INST_ID, STEP_ID, USER_ID, TRIGGER);

        ArgumentCaptor<ProcessInstanceCreateDTO> dto =
                ArgumentCaptor.forClass(ProcessInstanceCreateDTO.class);
        verify(processInstanceApplicationService).start(dto.capture(), eq(USER_ID));
        assertThat(dto.getValue().getTitle()).isEqualTo("出差申请");
        assertThat(dto.getValue().getVariables())
                .containsEntry("k1", "v1")
                .containsEntry("k2", "v2")
                .doesNotContainKey(" ");
        recordCaptorAssert("启动业务(1)：计划 1 份，成功 1 份，procKey=leave", true);
    }

    @Test
    @DisplayName("模式2：经办人(userType=2)优先于主办人(userType=1)，逐人启动")
    void 模式二经办人优先() {
        when(stepSignUserMapper.selectByInstIdAndStepId(INST_ID, "s2"))
                .thenReturn(List.of(signUser("u2", 2), signUser("u1", 1), signUser("u3", 2)));

        service().start(config("value", "leave", "example", "2", "addStepId", "s2"),
                INST_ID, STEP_ID, USER_ID, TRIGGER);

        ArgumentCaptor<ProcessInstanceCreateDTO> dto =
                ArgumentCaptor.forClass(ProcessInstanceCreateDTO.class);
        verify(processInstanceApplicationService, times(2)).start(dto.capture(), eq(USER_ID));
        assertThat(dto.getAllValues().get(0).getVariables())
                .containsEntry(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR, "u2");
        assertThat(dto.getAllValues().get(1).getVariables())
                .containsEntry(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR, "u3");
        recordCaptorAssert("启动业务(2)：计划 2 份，成功 2 份，procKey=leave", true);
    }

    @Test
    @DisplayName("模式2：无经办人回退主办人；null/空白 userId 与 null 行跳过")
    void 模式二回退主办人并跳过脏行() {
        StepSignUserPO blank = new StepSignUserPO();
        blank.setUserId("  ");
        blank.setUserType(2);
        when(stepSignUserMapper.selectByInstIdAndStepId(INST_ID, "s2"))
                .thenReturn(java.util.Arrays.asList(signUser("s1", 1), null, blank,
                        signUser("s2", 1)));

        service().start(config("value", "leave", "example", "2", "addStepId", "s2"),
                INST_ID, STEP_ID, USER_ID, TRIGGER);

        verify(processInstanceApplicationService, times(2)).start(any(), eq(USER_ID));
        recordCaptorAssert("启动业务(2)：计划 2 份，成功 2 份，procKey=leave", true);
    }

    @Test
    @DisplayName("模式2：未指定步骤（addStepId/relationStep 均空）→ 按模式1处理，不查签署表")
    void 模式二未指定步骤() {
        service().start(config("value", "leave", "example", "2"), INST_ID, STEP_ID, USER_ID, TRIGGER);

        verifyNoInteractions(stepSignUserMapper);
        verify(processInstanceApplicationService).start(any(), eq(USER_ID));
        recordCaptorAssert("启动业务(2)：计划 1 份，成功 1 份，procKey=leave", true);
    }

    @Test
    @DisplayName("模式2：查询签署表异常被吞掉，按模式1处理")
    void 模式二查询异常回退() {
        when(stepSignUserMapper.selectByInstIdAndStepId(INST_ID, "s2"))
                .thenThrow(new RuntimeException("db down"));

        service().start(config("value", "leave", "example", "2", "addStepId", "s2"),
                INST_ID, STEP_ID, USER_ID, TRIGGER);

        verify(processInstanceApplicationService).start(any(), eq(USER_ID));
        recordCaptorAssert("启动业务(2)：计划 1 份，成功 1 份，procKey=leave", true);
    }

    @Test
    @DisplayName("模式3：按最新 procInfo(procId/version/modelid) 解析首步人员；空回退操作人")
    void 模式三按首步解析() {
        ProcInfoPO latest = new ProcInfoPO();
        latest.setProcId("p-9");
        latest.setVersion(4);
        latest.setModelid("m-9");
        when(procInfoMapper.selectLatestByKey("leave")).thenReturn(latest);
        when(workflowStartStepApplicationService.resolveStartStepUsers("leave", "p-9", 4, "m-9", USER_ID))
                .thenReturn(List.of());

        service().start(config("value", "leave", "example", "3"), INST_ID, STEP_ID, USER_ID, TRIGGER);

        verify(workflowStartStepApplicationService).resolveStartStepUsers("leave", "p-9", 4, "m-9", USER_ID);
        ArgumentCaptor<ProcessInstanceCreateDTO> dto =
                ArgumentCaptor.forClass(ProcessInstanceCreateDTO.class);
        verify(processInstanceApplicationService).start(dto.capture(), eq(USER_ID));
        assertThat(dto.getValue().getVariables())
                .containsEntry(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR, USER_ID);
        recordCaptorAssert("启动业务(3)：计划 1 份，成功 1 份，procKey=leave", true);
    }

    @Test
    @DisplayName("模式3：procInfo 不存在时按 null 三参解析；解析异常按原样向外抛出（不记结果）")
    void 模式三procInfo缺失解析异常外抛() {
        when(procInfoMapper.selectLatestByKey("leave")).thenReturn(null);
        when(workflowStartStepApplicationService.resolveStartStepUsers(eq("leave"), isNull(), isNull(), isNull(), eq(USER_ID)))
                .thenThrow(new RuntimeException("resolve fail"));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> service().start(config("value", "leave", "example", "3"),
                        INST_ID, STEP_ID, USER_ID, TRIGGER))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("resolve fail");

        verifyNoInteractions(appendFunExecutorService);
        verifyNoInteractions(processInstanceApplicationService);
    }

    @Test
    @DisplayName("模式3：解析出多人时逐人启动，成功数按实际统计")
    void 模式三多人启动() {
        when(procInfoMapper.selectLatestByKey(anyString())).thenReturn(new ProcInfoPO());
        when(workflowStartStepApplicationService.resolveStartStepUsers(any(), any(), any(), any(), any()))
                .thenReturn(List.of("a", "b"));
        doThrow(new RuntimeException("fail")).when(processInstanceApplicationService)
                .start(any(), eq(USER_ID));

        service().start(config("value", "leave", "example", "3"), INST_ID, STEP_ID, USER_ID, TRIGGER);

        verify(processInstanceApplicationService, times(2)).start(any(), eq(USER_ID));
        recordCaptorAssert("启动业务(3)：计划 2 份，成功 0 份，procKey=leave", false);
    }

    private static StepSignUserPO signUser(String userId, Integer userType) {
        StepSignUserPO po = new StepSignUserPO();
        po.setUserId(userId);
        po.setUserType(userType);
        return po;
    }
}
