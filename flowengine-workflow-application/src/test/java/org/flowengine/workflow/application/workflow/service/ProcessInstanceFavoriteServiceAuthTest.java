package org.flowengine.workflow.application.workflow.service;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 收藏写入路径的参与人校验测试（20261018 安全审计）。
 *
 * <p><b>为什么这条单独测</b>：它绕过的是 {@code ProcessInstanceAccessGuard} 本身。
 * 用户先 {@code POST /{instId}/favorite} 建收藏（原先只校验实例存在），
 * 再 {@code GET /favorites} 就能拿到该实例的完整 {@code InstInfoVO}——
 * 等于在读权限之外开了一条侧门。锁住「守卫拒绝时不得落库」，侧门才算关上。</p>
 *
 * <p>守卫抛错后<b>不能</b>还有任何 {@code existsByUserAndInst} / {@code save} 调用：
 * 校验必须在最前面，否则校验形同虚设。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("ProcessInstanceFavoriteService 收藏归属校验")
class ProcessInstanceFavoriteServiceAuthTest {

    private static final String INST_ID = "064b8bf2bb7344ef8e368da880527e15";

    @Mock
    private InstFavoriteRepository instFavoriteRepository;
    @Mock
    private ProcessInstanceRepository processInstanceRepository;
    @Mock
    private ProcessOperateLogService processOperateLogService;
    @Mock
    private ProcessInstanceAccessGuard accessGuard;

    @InjectMocks
    private ProcessInstanceFavoriteService service;

    @Test
    @DisplayName("非参与人收藏被拒，且不得产生任何写库")
    void should_reject_non_participant_without_touching_db() {
        doThrow(WorkflowBusinessException.instanceAccessDenied(INST_ID))
                .when(accessGuard).assertReadableWithSession(INST_ID);

        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getLoginIdAsString).thenReturn("999");

            assertThatThrownBy(() -> service.favorite(INST_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .satisfies(e -> assertThat(((WorkflowBusinessException) e).getErrorCode())
                            .isEqualTo("INSTANCE_ACCESS_DENIED"));
        }

        // 校验必须最先发生：一旦先查了收藏、或者已经走到 save，侧门就是敞开的
        verify(instFavoriteRepository, never()).existsByUserAndInst(any(), any());
        verify(instFavoriteRepository, never()).save(any());
        verify(processInstanceRepository, never()).findById(any());
    }

    @Test
    @DisplayName("参与人收藏照常落库")
    void should_allow_participant() {
        when(instFavoriteRepository.existsByUserAndInst("1", INST_ID)).thenReturn(false);
        when(processInstanceRepository.findById(INST_ID))
                .thenReturn(Optional.of(ProcessInstance.builder().id(INST_ID).build()));
        when(instFavoriteRepository.save(any()))
                .thenReturn(org.flowengine.workflow.domain.model.instance.InstFavorite.builder()
                        .id(1L).userId("1").instId(INST_ID).createTime(LocalDateTime.now()).build());

        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getLoginIdAsString).thenReturn("1");

            service.favorite(INST_ID);
        }

        verify(accessGuard).assertReadableWithSession(INST_ID);
        verify(instFavoriteRepository).save(any());
    }
}
