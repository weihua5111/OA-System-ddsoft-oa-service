package org.flowengine.workflow.application.step;

import org.flowengine.workflow.application.step.dto.OaStepDTO;
import org.flowengine.workflow.application.step.dto.OaStepSaveRequest;
import org.flowengine.workflow.application.step.dto.OaVStepDTO;
import org.flowengine.workflow.application.step.dto.OaVStepSaveRequest;
import org.flowengine.workflow.application.step.dto.WorkflowWorkNameExpressionDTO;
import org.flowengine.workflow.application.step.dto.WorkflowWorkNameExpressionSaveRequest;
import org.flowengine.workflow.domain.repository.OaStepRepository;
import org.flowengine.workflow.domain.repository.OaVStepRepository;
import org.flowengine.workflow.domain.repository.WorkNameExpressionRepository;
import org.flowengine.workflow.domain.model.step.OaStep;
import org.flowengine.workflow.domain.model.step.OaVStep;
import org.flowengine.workflow.domain.model.definition.WorkNameExpression;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * StepConfigApplicationService 行为锁定（AD-002 第九批端口化前置安全网）。
 *
 * <p>锁住 DTO 逐字段装配、保存/更新分支参数位、默认表达式清位顺序。
 * 端口化只允许换注入类型，不允许改这些锁点。第九批端口化后 mock 类型同步改为 domain 端口/域投影，全部断言与锁点未改。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@DisplayName("StepConfigApplicationService 行为锁定（第九批）")
class StepConfigApplicationServiceBehaviorLockTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 0, 0);

    @Mock
    private OaStepRepository oaStepRepository;
    @Mock
    private OaVStepRepository oaVStepRepository;
    @Mock
    private WorkNameExpressionRepository workNameExpressionRepository;

    @InjectMocks
    private StepConfigApplicationService service;

    private static OaStep oaStep() {
        OaStep po = new OaStep();
        po.setId(1L);
        po.setModelid("m1");
        po.setStepid("s1");
        po.setName("步骤");
        po.setOrdnum(3);
        po.setVstepid(2);
        po.setCreateTime(T1);
        po.setUpdateTime(T2);
        return po;
    }

    private static OaVStep oaVStep() {
        OaVStep po = new OaVStep();
        po.setId(1L);
        po.setModelid("m1");
        po.setStepid("s1");
        po.setVstepid(2);
        po.setVstepname("虚拟步骤");
        po.setType("condition");
        po.setConditionExpr("x>1");
        po.setAssignType("user");
        po.setAssignValue("u1");
        po.setStepConfig("{}");
        po.setCreateTime(T1);
        po.setUpdateTime(T2);
        return po;
    }

    private static WorkNameExpression expression() {
        WorkNameExpression po = new WorkNameExpression();
        po.setId(1L);
        po.setProcId("p1");
        po.setExpressionText("expr");
        po.setExpressionName("名称");
        po.setIsDefault(true);
        po.setCreateUser(7L);
        po.setCreateTime(T1);
        po.setUpdateTime(T2);
        return po;
    }

    @Test
    @DisplayName("getOaStepsByModelId：DTO 八字段逐字装配")
    void oa步骤列表装配() {
        when(oaStepRepository.selectByModelId("m1")).thenReturn(List.of(oaStep()));
        List<OaStepDTO> list = service.getOaStepsByModelId("m1");
        assertThat(list).hasSize(1);
        OaStepDTO dto = list.get(0);
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getModelid()).isEqualTo("m1");
        assertThat(dto.getStepid()).isEqualTo("s1");
        assertThat(dto.getName()).isEqualTo("步骤");
        assertThat(dto.getOrdnum()).isEqualTo(3);
        assertThat(dto.getVstepid()).isEqualTo(2);
        assertThat(dto.getCreateTime()).isEqualTo(T1);
        assertThat(dto.getUpdateTime()).isEqualTo(T2);
    }

    @Test
    @DisplayName("saveOaStep：id 非空走 updateOaStep 六参，id 空走 insertOaStep 五参")
    void oa步骤保存分支() {
        OaStepSaveRequest req = new OaStepSaveRequest();
        req.setId(1L);
        req.setModelid("m1");
        req.setStepid("s1");
        req.setName("步骤");
        req.setOrdnum(3);
        req.setVstepid(2);
        service.saveOaStep(req);
        verify(oaStepRepository).updateOaStep(1L, "m1", "s1", "步骤", 3, 2);
        verify(oaStepRepository, never()).insertOaStep(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        req.setId(null);
        service.saveOaStep(req);
        verify(oaStepRepository).insertOaStep("m1", "s1", "步骤", 3, 2);
    }

    @Test
    @DisplayName("deleteOaStep：按主键删除")
    void oa步骤删除() {
        service.deleteOaStep(1L);
        verify(oaStepRepository).deleteById(1L);
    }

    @Test
    @DisplayName("getOaVStepsByModelId：DTO 十二字段逐字装配")
    void oa虚拟步骤列表装配() {
        when(oaVStepRepository.selectByModelId("m1")).thenReturn(List.of(oaVStep()));
        List<OaVStepDTO> list = service.getOaVStepsByModelId("m1");
        assertThat(list).hasSize(1);
        OaVStepDTO dto = list.get(0);
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getModelid()).isEqualTo("m1");
        assertThat(dto.getStepid()).isEqualTo("s1");
        assertThat(dto.getVstepid()).isEqualTo(2);
        assertThat(dto.getVstepname()).isEqualTo("虚拟步骤");
        assertThat(dto.getType()).isEqualTo("condition");
        assertThat(dto.getConditionExpr()).isEqualTo("x>1");
        assertThat(dto.getAssignType()).isEqualTo("user");
        assertThat(dto.getAssignValue()).isEqualTo("u1");
        assertThat(dto.getStepConfig()).isEqualTo("{}");
        assertThat(dto.getCreateTime()).isEqualTo(T1);
        assertThat(dto.getUpdateTime()).isEqualTo(T2);
    }

    @Test
    @DisplayName("saveOaVStep：id 非空走 updateOaVStep 七参（不含定位字段），id 空走 insertOaVStep 九参")
    void oa虚拟步骤保存分支() {
        OaVStepSaveRequest req = new OaVStepSaveRequest();
        req.setId(1L);
        req.setModelid("m1");
        req.setStepid("s1");
        req.setVstepid(2);
        req.setVstepname("虚拟步骤");
        req.setType("condition");
        req.setConditionExpr("x>1");
        req.setAssignType("user");
        req.setAssignValue("u1");
        req.setStepConfig("{}");
        service.saveOaVStep(req);
        verify(oaVStepRepository).updateOaVStep(1L, "虚拟步骤", "condition", "x>1", "user", "u1", "{}");

        req.setId(null);
        service.saveOaVStep(req);
        verify(oaVStepRepository).insertOaVStep("m1", "s1", 2, "虚拟步骤", "condition", "x>1", "user", "u1", "{}");
    }

    @Test
    @DisplayName("deleteOaVStep：按主键删除")
    void oa虚拟步骤删除() {
        service.deleteOaVStep(1L);
        verify(oaVStepRepository).deleteById(1L);
    }

    @Test
    @DisplayName("getWorkNameExpressions：DTO 八字段逐字装配")
    void 表达式列表装配() {
        when(workNameExpressionRepository.findByProcId("p1")).thenReturn(List.of(expression()));
        List<WorkflowWorkNameExpressionDTO> list = service.getWorkNameExpressions("p1");
        assertThat(list).hasSize(1);
        WorkflowWorkNameExpressionDTO dto = list.get(0);
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getProcId()).isEqualTo("p1");
        assertThat(dto.getExpressionText()).isEqualTo("expr");
        assertThat(dto.getExpressionName()).isEqualTo("名称");
        assertThat(dto.getIsDefault()).isTrue();
        assertThat(dto.getCreateUser()).isEqualTo(7L);
        assertThat(dto.getCreateTime()).isEqualTo(T1);
        assertThat(dto.getUpdateTime()).isEqualTo(T2);
    }

    @Test
    @DisplayName("saveWorkNameExpression：更新分支 isDefault=true 先清位再更新（顺序钉死）")
    void 表达式更新清位顺序() {
        WorkflowWorkNameExpressionSaveRequest req = new WorkflowWorkNameExpressionSaveRequest();
        req.setId(1L);
        req.setProcId("p1");
        req.setExpressionText("expr");
        req.setExpressionName("名称");
        req.setIsDefault(true);
        service.saveWorkNameExpression(req, 7L);
        InOrder order = inOrder(workNameExpressionRepository);
        order.verify(workNameExpressionRepository).clearDefaultByProcId("p1");
        order.verify(workNameExpressionRepository).updateExpression(1L, "expr", "名称", true);
    }

    @Test
    @DisplayName("saveWorkNameExpression：新增分支 isDefault=false 不清位，createUser 透传")
    void 表达式新增不清位() {
        WorkflowWorkNameExpressionSaveRequest req = new WorkflowWorkNameExpressionSaveRequest();
        req.setProcId("p1");
        req.setExpressionText("expr");
        req.setExpressionName("名称");
        req.setIsDefault(false);
        service.saveWorkNameExpression(req, 7L);
        verify(workNameExpressionRepository, never()).clearDefaultByProcId(org.mockito.ArgumentMatchers.any());
        verify(workNameExpressionRepository).insertExpression("p1", "expr", "名称", false, 7L);
    }

    @Test
    @DisplayName("saveWorkNameExpression：新增分支 isDefault=true 先清位再插入")
    void 表达式新增清位顺序() {
        WorkflowWorkNameExpressionSaveRequest req = new WorkflowWorkNameExpressionSaveRequest();
        req.setProcId("p1");
        req.setExpressionText("expr");
        req.setExpressionName("名称");
        req.setIsDefault(true);
        service.saveWorkNameExpression(req, 7L);
        InOrder order = inOrder(workNameExpressionRepository);
        order.verify(workNameExpressionRepository).clearDefaultByProcId("p1");
        order.verify(workNameExpressionRepository).insertExpression("p1", "expr", "名称", true, 7L);
    }

    @Test
    @DisplayName("deleteWorkNameExpression：按主键删除")
    void 表达式删除() {
        service.deleteWorkNameExpression(1L);
        verify(workNameExpressionRepository).deleteById(1L);
    }
}