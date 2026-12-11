package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.dto.StepSignVerifyDTO;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessAdvancedService} 行为锁定测试（AD-002 第八批端口化先行）。
 *
 * <p>端口化前锁住现状：加签验证四通道（当前办理人/加签人/发起人/管理员）与失败文案逐字、
 * 异常吞掉转「验证失败: 」前缀、临时签收权限门槛与幂等、插入字段集与 ASSIGN_ID 主键回写
 * （signUserId 响应取 insert 后的 getId()）、紧急程度/工作名称的权限文案差异与 0 行失败文案。
 * 端口化只允许替换注入类型，断言不得改动。
 * 第八批端口化后：mock 类型已换为 domain 端口，断言与端口化前逐字一致。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessAdvancedService 行为锁定")
@Tag("dev")
class ProcessAdvancedServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "Activity_approve";
    private static final String USER_ID = "1001";
    private static final String TARGET_USER = "2002";

    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;

    @InjectMocks
    private ProcessAdvancedService service;

    private static InstInfo inst(String starter) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setStarter(starter);
        return po;
    }

    private static InstStep step(String stepId, String dealUser) {
        InstStep po = new InstStep();
        po.setStepId(stepId);
        po.setDealUser(dealUser);
        return po;
    }

    private static StepSignUser sign(String userId, String stepid) {
        StepSignUser po = new StepSignUser();
        po.setUserId(userId);
        po.setStepid(stepid);
        return po;
    }

    private void stubBase(String starter) {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(starter)));
        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(List.of(step(STEP_ID, "9999")));
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());
    }

    // ==================== verifyStepSign ====================

    @Test
    @DisplayName("加签验证: 实例不存在时不可加签且文案逐字")
    void 加签验证_实例不存在_文案逐字() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

        assertThat(result.getInstId()).isEqualTo(INST_ID);
        assertThat(result.getStepId()).isEqualTo(STEP_ID);
        assertThat(result.getUserId()).isEqualTo(USER_ID);
        assertThat(result.getCanSign()).isFalse();
        assertThat(result.getMessage()).isEqualTo("流程实例不存在");
        verify(instStepQueryRepository, never()).findStepsByInstId(anyString());
    }

    @Test
    @DisplayName("加签验证: 步骤列表为 null 或空时文案「流程步骤不存在」")
    void 加签验证_步骤为空_文案逐字() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888")));
        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(null);

        StepSignVerifyDTO nullSteps = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);
        assertThat(nullSteps.getCanSign()).isFalse();
        assertThat(nullSteps.getMessage()).isEqualTo("流程步骤不存在");

        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(List.of());
        StepSignVerifyDTO emptySteps = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);
        assertThat(emptySteps.getCanSign()).isFalse();
        assertThat(emptySteps.getMessage()).isEqualTo("流程步骤不存在");
    }

    @Test
    @DisplayName("加签验证: 当前步骤办理人可加签且标记位正确")
    void 加签验证_当前办理人_可加签() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888")));
        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(List.of(step(STEP_ID, USER_ID)));
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

            assertThat(result.getCanSign()).isTrue();
            assertThat(result.getCurrentStepHandler()).isTrue();
            assertThat(result.getSignUser()).isFalse();
            assertThat(result.getStarter()).isFalse();
            assertThat(result.getMessage()).isEqualTo("可以加签");
        }
    }

    @Test
    @DisplayName("加签验证: 加签人按 userId+stepid 双匹配命中")
    void 加签验证_加签人_可加签() {
        stubBase("8888");
        when(stepSignUserRepository.listByInstId(INST_ID))
                .thenReturn(List.of(sign(USER_ID, "other_step"), sign(USER_ID, STEP_ID)));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

            assertThat(result.getCanSign()).isTrue();
            assertThat(result.getSignUser()).isTrue();
            assertThat(result.getCurrentStepHandler()).isFalse();
        }
    }

    @Test
    @DisplayName("加签验证: 发起人可加签")
    void 加签验证_发起人_可加签() {
        stubBase(USER_ID);

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

            assertThat(result.getCanSign()).isTrue();
            assertThat(result.getStarter()).isTrue();
        }
    }

    @Test
    @DisplayName("加签验证: 管理员通道放行（登录态判定，非硬编码 userId）")
    void 加签验证_管理员_可加签() {
        stubBase("8888");

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

            assertThat(result.getCanSign()).isTrue();
            assertThat(result.getCurrentStepHandler()).isFalse();
            assertThat(result.getSignUser()).isFalse();
            assertThat(result.getStarter()).isFalse();
        }
    }

    @Test
    @DisplayName("加签验证: 四通道全不命中时无权文案逐字")
    void 加签验证_无权_文案逐字() {
        stubBase("8888");

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

            assertThat(result.getCanSign()).isFalse();
            assertThat(result.getMessage()).isEqualTo("无权在此步骤加签");
        }
    }

    @Test
    @DisplayName("加签验证: 查询异常被吞掉转「验证失败: 」前缀")
    void 加签验证_异常_验证失败前缀() {
        when(instInfoRepository.findByInstId(INST_ID)).thenThrow(new RuntimeException("db down"));

        StepSignVerifyDTO result = service.verifyStepSign(INST_ID, STEP_ID, USER_ID);

        assertThat(result.getCanSign()).isFalse();
        assertThat(result.getMessage()).isEqualTo("验证失败: db down");
    }

    // ==================== addTempSignUser ====================

    @Test
    @DisplayName("临时签收: 验证不通过时抛业务异常且文案取验证结果")
    void 临时签收_验证失败_抛验证文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addTempSignUser(INST_ID, STEP_ID, TARGET_USER, USER_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
        verify(stepSignUserRepository, never()).insert(any(StepSignUser.class));
    }

    @Test
    @DisplayName("临时签收: 已在签收列表时幂等成功且不再插入")
    void 临时签收_已存在_幂等成功() {
        stubBase(USER_ID);
        when(stepSignUserRepository.listByInstId(INST_ID))
                .thenReturn(List.of(sign(TARGET_USER, STEP_ID)));

        Map<String, Object> result = service.addTempSignUser(INST_ID, STEP_ID, TARGET_USER, USER_ID);

        assertThat(result.get("success")).isEqualTo(true);
        assertThat(result.get("message")).isEqualTo("用户已在签收列表中");
        assertThat(result).doesNotContainKey("signUserId");
        verify(stepSignUserRepository, never()).insert(any(StepSignUser.class));
    }

    @Test
    @DisplayName("临时签收: 新插入字段集逐字且响应 signUserId 取 ASSIGN_ID 回写主键")
    void 临时签收_新插入_字段集与主键回写() {
        stubBase(USER_ID);
        doAnswer(invocation -> {
            StepSignUser po = invocation.getArgument(0);
            po.setId(99L);
            return 1;
        }).when(stepSignUserRepository).insert(any(StepSignUser.class));

        Map<String, Object> result = service.addTempSignUser(INST_ID, STEP_ID, TARGET_USER, USER_ID);

        ArgumentCaptor<StepSignUser> captor = ArgumentCaptor.forClass(StepSignUser.class);
        verify(stepSignUserRepository).insert(captor.capture());
        StepSignUser inserted = captor.getValue();
        assertThat(inserted.getStepSignUserId()).isNotBlank();
        assertThat(inserted.getInstid()).isEqualTo(INST_ID);
        assertThat(inserted.getStepid()).isEqualTo(STEP_ID);
        assertThat(inserted.getUserId()).isEqualTo(TARGET_USER);
        assertThat(inserted.getUserType()).isEqualTo(1);
        assertThat(inserted.getDelFlag()).isEqualTo(0);

        assertThat(result.get("success")).isEqualTo(true);
        assertThat(result.get("message")).isEqualTo("添加成功");
        assertThat(result.get("signUserId")).isEqualTo(99L);
    }

    // ==================== changeUrgency ====================

    @Test
    @DisplayName("紧急程度: 实例不存在文案逐字")
    void 紧急程度_实例不存在_文案逐字() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeUrgency(INST_ID, "urgent", USER_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
    }

    @Test
    @DisplayName("紧急程度: 非发起人非管理员拒绝文案逐字")
    void 紧急程度_无权_文案逐字() {
        stubBase("8888");

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.changeUrgency(INST_ID, "urgent", USER_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("只有流程发起人或管理员可以修改紧急程度");
        }
    }

    @Test
    @DisplayName("紧急程度: userId 为 null 且非管理员时拒绝")
    void 紧急程度_userId为null_拒绝() {
        stubBase("8888");

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.changeUrgency(INST_ID, "urgent", null))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("只有流程发起人或管理员可以修改紧急程度");
        }
    }

    @Test
    @DisplayName("紧急程度: 发起人修改成功返回三键")
    void 紧急程度_发起人_成功() {
        stubBase(USER_ID);
        when(instInfoRepository.updateUrgency(INST_ID, "urgent")).thenReturn(1);

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            Map<String, Object> result = service.changeUrgency(INST_ID, "urgent", USER_ID);

            assertThat(result.get("success")).isEqualTo(true);
            assertThat(result.get("message")).isEqualTo("修改成功");
            assertThat(result.get("urgency")).isEqualTo("urgent");
        }
    }

    @Test
    @DisplayName("紧急程度: 管理员通道同样放行")
    void 紧急程度_管理员_成功() {
        stubBase("8888");
        when(instInfoRepository.updateUrgency(INST_ID, "urgent")).thenReturn(1);

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            Map<String, Object> result = service.changeUrgency(INST_ID, "urgent", USER_ID);
            assertThat(result.get("success")).isEqualTo(true);
        }
    }

    @Test
    @DisplayName("紧急程度: 更新 0 行时失败文案逐字")
    void 紧急程度_更新零行_文案逐字() {
        stubBase(USER_ID);
        when(instInfoRepository.updateUrgency(INST_ID, "urgent")).thenReturn(0);

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.changeUrgency(INST_ID, "urgent", USER_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("修改紧急程度失败");
        }
    }

    // ==================== updateWorkName ====================

    @Test
    @DisplayName("工作名称: 实例不存在文案逐字")
    void 工作名称_实例不存在_文案逐字() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateWorkName(INST_ID, "新名称", USER_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
    }

    @Test
    @DisplayName("工作名称: 非发起人非管理员拒绝文案逐字（与紧急程度文案不同）")
    void 工作名称_无权_文案逐字() {
        stubBase("8888");

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.updateWorkName(INST_ID, "新名称", USER_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("只有流程发起人可以修改工作名称");
        }
    }

    @Test
    @DisplayName("工作名称: 发起人修改成功返回三键")
    void 工作名称_发起人_成功() {
        stubBase(USER_ID);
        when(instInfoRepository.updateWorkName(INST_ID, "新名称")).thenReturn(1);

        Map<String, Object> result = service.updateWorkName(INST_ID, "新名称", USER_ID);

        assertThat(result.get("success")).isEqualTo(true);
        assertThat(result.get("message")).isEqualTo("修改成功");
        assertThat(result.get("workName")).isEqualTo("新名称");
    }

    @Test
    @DisplayName("工作名称: 更新 0 行时失败文案逐字")
    void 工作名称_更新零行_文案逐字() {
        stubBase(USER_ID);
        when(instInfoRepository.updateWorkName(INST_ID, "新名称")).thenReturn(0);

        assertThatThrownBy(() -> service.updateWorkName(INST_ID, "新名称", USER_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("修改工作名称失败");
    }
}