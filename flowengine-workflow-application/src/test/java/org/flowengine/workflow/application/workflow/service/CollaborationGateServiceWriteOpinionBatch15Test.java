package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepUserConfigResolveService;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * {@link CollaborationGateService#writeOpinion} 第十五批端口化行为锁定。
 *
 * <p>迁移前直连 {@code opinionMapper.insert(OpinionPO)}，端口化后走
 * {@code OpinionRepository#insertSelective(OpinionWrite)}。本测试钉死：
 * ① 空 task / 空白 opinion 早退不写库（既有短路条件）；
 * ② 显式 opinionId（32 位无横线 UUID）+ fillOpinionOperator 补列 +
 *    NOT NULL 列显式赋值集（department/startTime/postTime/createTime/progress/
 *    efficiency/forceStatus/delFlag/type/approvalResult）逐字段保持；
 * ③ 走 insertSelective（BaseMapper.insert null 列省略通道），不串到 insertFullColumns。
 */
@DisplayName("CollaborationGateService.writeOpinion 端口化行为锁定（第十五批）")
@Tag("dev")
class CollaborationGateServiceWriteOpinionBatch15Test {

    private final InstInfoRepository instInfoRepository = mock(InstInfoRepository.class);
    private final StepSignUserRepository stepSignUserRepository = mock(StepSignUserRepository.class);
    private final OpinionRepository opinionRepository = mock(OpinionRepository.class);
    private final ProcessOperateLogRepository processOperateLogRepository = mock(ProcessOperateLogRepository.class);
    private final NotificationApplicationService notificationApplicationService =
            mock(NotificationApplicationService.class);
    private final TaskSupportService taskSupportService = mock(TaskSupportService.class);
    private final StepSettingDocLocator stepSettingDocLocator = mock(StepSettingDocLocator.class);
    private final StepUserConfigResolveService stepUserConfigResolveService =
            mock(StepUserConfigResolveService.class);

    private final CollaborationGateService service = new CollaborationGateService(
            instInfoRepository, stepSignUserRepository, opinionRepository, processOperateLogRepository,
            notificationApplicationService, taskSupportService, new ObjectMapper(),
            stepSettingDocLocator, stepUserConfigResolveService);

    private static StepSignUser task() {
        StepSignUser task = new StepSignUser();
        task.setInstid("inst-1");
        task.setStepid("step-1");
        task.setTaskId("task-1");
        return task;
    }

    @Test
    @DisplayName("task 为 null 或 opinion 空白：早退，不触碰意见端口")
    void 空白意见早退() {
        service.writeOpinion(null, "u-1", "意见", 1);
        service.writeOpinion(task(), "u-1", null, 1);
        service.writeOpinion(task(), "u-1", "  ", 1);

        verifyNoInteractions(opinionRepository, taskSupportService);
    }

    @Test
    @DisplayName("正常写入：显式 opinionId + 补列 + NOT NULL 列集逐字对齐迁移前，走 insertSelective")
    void 会签意见字段集逐字锁定() {
        service.writeOpinion(task(), "1001", "同意", null);

        ArgumentCaptor<OpinionWrite> captor = ArgumentCaptor.forClass(OpinionWrite.class);
        verify(opinionRepository).insertSelective(captor.capture());
        OpinionWrite w = captor.getValue();

        assertThat(w.getOpinionId()).hasSize(32).doesNotContain("-");
        assertThat(w.getStepId()).isEqualTo("step-1");
        assertThat(w.getInstId()).isEqualTo("inst-1");
        assertThat(w.getContent()).isEqualTo("同意");
        assertThat(w.getOpinionTypeCode()).isEqualTo("approve");
        assertThat(w.isOpinionTypeStrInvoked()).isTrue();
        // approvalResult 传 null 时缺省 1（迁移前三元表达式口径）
        assertThat(w.getApprovalResult()).isEqualTo(1);
        assertThat(w.getDepartment()).isEmpty();
        assertThat(w.getProgress()).isEmpty();
        assertThat(w.getEfficiency()).isZero();
        assertThat(w.getForceStatus()).isZero();
        assertThat(w.getDelFlag()).isZero();
        assertThat(w.getType()).isEqualTo("host");
        LocalDateTime now = w.getCreateTime();
        assertThat(now).isNotNull();
        assertThat(w.getStartTime()).isEqualTo(now);
        assertThat(w.getPostTime()).isEqualTo(now);
        // 未建模的列（attachments/score/taskId 等）不在投影上，BaseMapper.insert 列省略口径的前提
        assertThat(w.getUserId()).isNull();
        assertThat(w.getLoginName()).isNull();

        // 统一走 fillOpinionOperator 补 loginName/userName/approver（登录态优先，userId 兜底）
        verify(taskSupportService).fillOpinionOperator(w, "1001");
        verify(opinionRepository, never()).insertFullColumns(any(OpinionWrite.class));
    }

    @Test
    @DisplayName("approvalResult 显式传入时原样落列（不回落默认 1）")
    void 显式审批结果原样携带() {
        service.writeOpinion(task(), "1001", "不同意", 2);

        ArgumentCaptor<OpinionWrite> captor = ArgumentCaptor.forClass(OpinionWrite.class);
        verify(opinionRepository).insertSelective(captor.capture());
        assertThat(captor.getValue().getApprovalResult()).isEqualTo(2);
    }
}
