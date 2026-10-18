package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstSubscribeRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessInstanceAccessGuard} 读侧放行/拒绝判定测试（20261018 安全审计 H-3）。
 *
 * <p><b>为什么用单测锁、而不是靠动态联调</b>：H-3 的拒绝路径要在真实环境复现，
 * 需要「一个登录用户 + 一个与实例完全无关的账号」两份凭据。而本仓 dev 库只有 2 个实例、
 * 口令由使用者自定，联调不可重复，也不该由改动方去猜口令。把判定矩阵钉在单测里，
 * 才是能长期复用的回归防线。</p>
 *
 * <p><b>本轮锁定的两处新判定来源</b>：①办理人取 {@code deal_user} 与引擎任务记录的并集，
 * 缺前者会让「我办理的」列表点得进的实例在详情被判 403；②用户侧接口无会话即拒绝，
 * 缺这条则 fail-open 会随排除路径配置变动悄悄回来。两条缺任一，本测试即红。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("ProcessInstanceAccessGuard 实例读权限判定")
class ProcessInstanceAccessGuardTest {

    private static final String INST_ID = "064b8bf2bb7344ef8e368da880527e15";
    private static final String STARTER_ID = "1";
    private static final String OUTSIDER_ID = "999";

    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private InstCcRepository instCcRepository;
    @Mock
    private InstSubscribeRepository instSubscribeRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private SysUserRepository sysUserRepository;

    @InjectMocks
    private ProcessInstanceAccessGuard guard;

    /**
     * 铺「与本实例无任何关系」的基线，各用例只叠加自己要验的那一条。
     *
     * <p>刻意不 stub {@code hasTaskForUser}：Mockito 默认返回 false 就是这里要的语义，
     * 而一旦 stub 成 false，遇到 deal_user 提前命中的用例就会变成多余桩而让测试失败。</p>
     *
     * <p>{@code userId} 必须传当前登录人：Mockito 严格桩下，按 A 打的桩被 B 调用
     * 报的是 PotentialStubbingProblem 而不是断言失败，会把真正的失败原因盖掉。</p>
     */
    private void givenNoRelationAtAll(String userId) {
        when(instInfoRepository.findByInstId(INST_ID))
                .thenReturn(Optional.of(InstInfo.builder().instId(INST_ID).starter(STARTER_ID).build()));
        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(List.of());
        when(instCcRepository.findByInstIdAndUserId(INST_ID, userId)).thenReturn(List.of());
        when(instSubscribeRepository.existsByUserAndInst(INST_ID, userId)).thenReturn(0);
    }

    @Test
    @DisplayName("与实例无任何关系的用户被拒绝")
    void should_reject_user_with_no_relation() {
        givenNoRelationAtAll(OUTSIDER_ID);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatThrownBy(() -> guard.assertReadableWithSession(INST_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .satisfies(e -> assertThat(((WorkflowBusinessException) e).getErrorCode())
                            .isEqualTo("INSTANCE_ACCESS_DENIED"));
        }
    }

    @Test
    @DisplayName("取不到登录会话时拒绝，而不是放行（用户侧 fail-closed）")
    void should_reject_when_no_login_session() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(null);

            assertThatThrownBy(() -> guard.assertReadableWithSession(INST_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .satisfies(e -> assertThat(((WorkflowBusinessException) e).getErrorCode())
                            .isEqualTo("INSTANCE_ACCESS_DENIED"));
        }
        // 没有会话就没有「这个人是谁」，再查库既无意义也只会掩盖真正的问题
        verify(instInfoRepository, never()).findByInstId(anyString());
    }

    @Test
    @DisplayName("取不到登录会话时，legacy 链路用的 assertReadable 维持放行")
    void should_still_pass_through_on_legacy_variant() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(null);

            assertThatCode(() -> guard.assertReadable(INST_ID)).doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("发起人可以查看自己的实例")
    void should_allow_starter() {
        givenNoRelationAtAll(STARTER_ID);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(STARTER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatCode(() -> guard.assertReadableWithSession(INST_ID)).doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("deal_user 逗号串中的任一办理人都可以查看")
    void should_allow_handler_from_comma_separated_deal_user() {
        givenNoRelationAtAll(OUTSIDER_ID);
        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(List.of(
                InstStep.builder().stepId("s1").dealUser("888," + OUTSIDER_ID + ",777").build()));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatCode(() -> guard.assertReadableWithSession(INST_ID)).doesNotThrowAnyException();
        }
        // deal_user 已命中就不该再打引擎，避免每个读请求多一次 Flowable 查询
        verify(flowableEngineGateway, never()).hasTaskForUser(anyString(), anyString());
    }

    @Test
    @DisplayName("deal_user 未命中但引擎侧有任务记录时放行（对齐「我办理的」列表口径）")
    void should_allow_handler_from_engine_task_record() {
        givenNoRelationAtAll(OUTSIDER_ID);
        when(flowableEngineGateway.hasTaskForUser(INST_ID, OUTSIDER_ID)).thenReturn(true);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatCode(() -> guard.assertReadableWithSession(INST_ID)).doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("被抄送人可以查看")
    void should_allow_cc_user() {
        givenNoRelationAtAll(OUTSIDER_ID);
        when(instCcRepository.findByInstIdAndUserId(INST_ID, OUTSIDER_ID))
                .thenReturn(List.of(InstCc.builder().instId(INST_ID).build()));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatCode(() -> guard.assertReadableWithSession(INST_ID)).doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("订阅者可以查看")
    void should_allow_subscriber() {
        givenNoRelationAtAll(OUTSIDER_ID);
        when(instSubscribeRepository.existsByUserAndInst(INST_ID, OUTSIDER_ID)).thenReturn(1);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatCode(() -> guard.assertReadableWithSession(INST_ID)).doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("超管不受参与人关系限制")
    void should_allow_admin_without_any_relation() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(true);

            assertThatCode(() -> guard.assertReadableWithSession(INST_ID)).doesNotThrowAnyException();
        }
        verify(instInfoRepository, never()).findByInstId(anyString());
    }

    @Test
    @DisplayName("引擎不可用时只跳过该来源，不能把拒绝翻成放行")
    void should_not_flip_verdict_when_engine_unavailable() {
        givenNoRelationAtAll(OUTSIDER_ID);
        when(flowableEngineGateway.hasTaskForUser(anyString(), anyString()))
                .thenThrow(new IllegalStateException("engine down"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OUTSIDER_ID);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            // 引擎挂了不能变成「人人可读」，其余来源都判否时仍然必须拒绝
            assertThatThrownBy(() -> guard.assertReadableWithSession(INST_ID))
                    .isInstanceOf(WorkflowBusinessException.class);
        }
    }

    @Test
    @DisplayName("instId 为空按参数错误报，不是按无权")
    void should_report_empty_inst_id_as_not_found() {
        assertThatThrownBy(() -> guard.assertReadableWithSession(" "))
                .isInstanceOf(WorkflowBusinessException.class)
                .satisfies(e -> assertThat(((WorkflowBusinessException) e).getErrorCode())
                        .isEqualTo("INSTANCE_NOT_FOUND"));
    }
}
