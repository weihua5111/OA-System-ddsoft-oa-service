package org.flowengine.workflow.infrastructure.service;

import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackableStep;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowable.engine.ProcessEngine;
import org.flowable.task.api.Task;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessRejectDomainServiceImpl} 可退回步骤过滤的行为锁定测试。
 *
 * <p>存量缺陷：getBackableSteps / findPrevApprovedStep 拿字符串 "approve"/"pass"
 * 与 OpinionPO.getOpinionType()（Integer 码，approve=3）比较恒 false，两条路径恒空。
 * 修正后按 Integer 码 3 过滤；"pass" 属 approvalResult 码表，全仓无 opinionType 写入方，不参与比较。
 * 本测试钉死：码 3 命中、码 4/0/null 排除、按 createTime 取最新、排除当前步骤、
 * rejectToPrevStep 能真正找到上一步审批记录。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessRejectDomainServiceImpl 可退回步骤按 Integer 码过滤")
@Tag("dev")
class ProcessRejectDomainServiceImplBackableStepsTest {

    private static final String INST_ID = "inst-001";
    private static final String CURRENT_STEP = "step-cur";
    private static final String USER_ID = "1001";

    @Mock
    private InstInfoMapper instInfoMapper;
    @Mock
    private StepSignUserMapper stepSignUserMapper;
    @Mock
    private OpinionMapper opinionMapper;
    @Mock
    private InstBackMapper instBackMapper;
    @Mock
    private FlowableEngineService flowableEngineService;
    @Mock
    private ProcessEngine processEngine;
    @Mock
    private SysUserMapper sysUserMapper;

    @InjectMocks
    private ProcessRejectDomainServiceImpl service;

    private static OpinionPO opinion(String stepId, Integer type, String userId, LocalDateTime createTime) {
        OpinionPO po = new OpinionPO();
        po.setInstId(INST_ID);
        po.setStepId(stepId);
        po.setOpinionType(type);
        po.setUserId(userId);
        po.setCreateTime(createTime);
        return po;
    }

    @Test
    @DisplayName("getBackableSteps：只命中 opinionType=3（approve），4/0/null 一律排除")
    void 可退回步骤只命中approve码3() {
        when(opinionMapper.selectByInstId(INST_ID)).thenReturn(List.of(
                opinion("step-a", 3, "2001", LocalDateTime.of(2026, 12, 1, 9, 0)),
                opinion("step-b", 4, "2002", LocalDateTime.of(2026, 12, 1, 10, 0)),
                opinion("step-c", 0, "2003", LocalDateTime.of(2026, 12, 1, 11, 0)),
                opinion("step-d", null, "2004", LocalDateTime.of(2026, 12, 1, 12, 0))
        ));

        List<BackableStep> steps = service.getBackableSteps(INST_ID, CURRENT_STEP);

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0).stepId()).isEqualTo("step-a");
        assertThat(steps.get(0).userId()).isEqualTo("2001");
        assertThat(steps.get(0).backTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
    }

    @Test
    @DisplayName("getBackableSteps：同步骤多条 approve 按 createTime 取最新一条")
    void 同步骤取最新审批() {
        when(opinionMapper.selectByInstId(INST_ID)).thenReturn(List.of(
                opinion("step-a", 3, "2001", LocalDateTime.of(2026, 12, 1, 9, 0)),
                opinion("step-a", 3, "2009", LocalDateTime.of(2026, 12, 1, 11, 0)),
                opinion("step-a", 3, "2005", LocalDateTime.of(2026, 12, 1, 10, 0))
        ));

        List<BackableStep> steps = service.getBackableSteps(INST_ID, CURRENT_STEP);

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0).userId()).isEqualTo("2009");
        assertThat(steps.get(0).backTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 11, 0));
    }

    @Test
    @DisplayName("getBackableSteps：当前步骤即使有 approve 记录也被排除")
    void 排除当前步骤() {
        when(opinionMapper.selectByInstId(INST_ID)).thenReturn(List.of(
                opinion(CURRENT_STEP, 3, "2001", LocalDateTime.of(2026, 12, 1, 12, 0)),
                opinion("step-a", 3, "2002", LocalDateTime.of(2026, 12, 1, 9, 0))
        ));

        List<BackableStep> steps = service.getBackableSteps(INST_ID, CURRENT_STEP);

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0).stepId()).isEqualTo("step-a");
    }

    @Test
    @DisplayName("getBackableSteps：全为非 approve 码时返回空列表（旧行为恒空，新行为按码过滤后仍可为空）")
    void 无approve记录返回空() {
        when(opinionMapper.selectByInstId(INST_ID)).thenReturn(List.of(
                opinion("step-a", 4, "2001", LocalDateTime.of(2026, 12, 1, 9, 0)),
                opinion("step-b", 5, "2002", LocalDateTime.of(2026, 12, 1, 10, 0))
        ));

        assertThat(service.getBackableSteps(INST_ID, CURRENT_STEP)).isEmpty();
    }

    private void stubRejectToPrevHappyPath(List<OpinionPO> opinions) {
        InstInfoPO instInfo = new InstInfoPO();
        instInfo.setInstId(INST_ID);
        instInfo.setStatus(1);
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(instInfo);

        StepSignUserPO signUser = new StepSignUserPO();
        signUser.setInstid(INST_ID);
        signUser.setStepid(CURRENT_STEP);
        signUser.setUserId(USER_ID);
        signUser.setUserType(1);
        signUser.setDealStatus(0);
        signUser.setTaskId("task-1");
        when(stepSignUserMapper.selectByInstId(INST_ID)).thenReturn(List.of(signUser));
        when(opinionMapper.selectByInstId(INST_ID)).thenReturn(opinions);
    }

    @Test
    @DisplayName("rejectToPrevStep：findPrevApprovedStep 按码 3 找到上一步，排除当前步骤与更晚的 reject 记录")
    void 退回上一步命中approve码3() {
        stubRejectToPrevHappyPath(List.of(
                opinion("step-prev", 3, "2002", LocalDateTime.of(2026, 12, 1, 9, 0)),
                opinion(CURRENT_STEP, 3, "2003", LocalDateTime.of(2026, 12, 1, 10, 0)),
                opinion("step-x", 4, "2004", LocalDateTime.of(2026, 12, 1, 11, 0))
        ));
        Task currentTask = mock(Task.class);
        when(currentTask.getId()).thenReturn("task-1");
        when(flowableEngineService.getTaskById("task-1")).thenReturn(currentTask);

        BackResult result = service.rejectToPrevStep(INST_ID, CURRENT_STEP, USER_ID, "张三", "材料不全");

        assertThat(result.success()).isTrue();
        assertThat(result.toStepId()).isEqualTo("step-prev");
        assertThat(result.toUserId()).isEqualTo("2002");

        ArgumentCaptor<InstBackPO> backCaptor = ArgumentCaptor.forClass(InstBackPO.class);
        verify(instBackMapper).insert(backCaptor.capture());
        assertThat(backCaptor.getValue().getToStepId()).isEqualTo("step-prev");
        assertThat(backCaptor.getValue().getToUserId()).isEqualTo("2002");
        assertThat(backCaptor.getValue().getBackType()).isEqualTo(2);

        ArgumentCaptor<OpinionPO> opinionCaptor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(opinionCaptor.capture());
        assertThat(opinionCaptor.getValue().getOpinionType()).isEqualTo(5);
    }

    @Test
    @DisplayName("rejectToPrevStep：只有 reject/unknown 码记录时仍抛「未找到上一步审批记录」")
    void 无approve记录退回上一步失败() {
        stubRejectToPrevHappyPath(List.of(
                opinion("step-a", 4, "2002", LocalDateTime.of(2026, 12, 1, 9, 0)),
                opinion("step-b", 0, "2003", LocalDateTime.of(2026, 12, 1, 10, 0))
        ));

        assertThatThrownBy(() -> service.rejectToPrevStep(INST_ID, CURRENT_STEP, USER_ID, "张三", "意见"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("未找到上一步审批记录");
    }
}