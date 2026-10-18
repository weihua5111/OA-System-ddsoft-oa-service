package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

/**
 * {@link ProcessInstanceApplicationService#getByInstId} 的判定顺序测试
 * （20261018 安全审计 H-3）。
 *
 * <p>锁的是<b>顺序</b>，且本用例本身就是一次纠错的留痕：最初的实现是
 * 「先 {@code getByIdAsVO} 再 {@code assertReadableWithSession}」，注释称顺序不能反，
 * 理由是「先确认存在再判权限，避免用报错差异探测 instId 是否存在」——
 * <b>这条论证方向写反了</b>，它描述的正是该顺序自身的缺陷：</p>
 *
 * <ul>
 *   <li>先取实例：不存在的 instId → {@code instanceNotFound}；存在但非参与人 → {@code instanceAccessDenied}
 *       两者响应可区分，普通账号遍历即可枚举全租户哪些审批实例在流转；</li>
 *   <li>先判权限：两条路径都落到 {@code instanceAccessDenied}，响应完全一致，预言机消失。</li>
 * </ul>
 *
 * <p>{@code assertReadableWithSession} 自行查询参与人、不依赖实例 VO，所以前置是安全的。
 * 代价是访问一个已删除的流程会看到「无权访问」而非「不存在」——用可诊断性换不可枚举性，
 * 这个取舍是有意的，所以必须用测试钉住，防止后人「顺手优化」把顺序改回去。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("ProcessInstanceApplicationService 实例读判定顺序")
class ProcessInstanceApplicationServiceAuthOrderTest {

    private static final String INST_ID = "064b8bf2bb7344ef8e368da880527e15";

    @Mock
    private ProcessInstanceBasicService basicService;
    @Mock
    private ProcessInstanceAccessGuard accessGuard;

    @InjectMocks
    private ProcessInstanceApplicationService service;

    @Test
    @DisplayName("判权先于取数：守卫不放行时根本不查实例")
    void should_check_permission_before_loading_instance() {
        doThrow(WorkflowBusinessException.instanceAccessDenied(INST_ID))
                .when(accessGuard).assertReadableWithSession(INST_ID);

        assertThatThrownBy(() -> service.getByInstId(INST_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .satisfies(e -> assertThat(((WorkflowBusinessException) e).getErrorCode())
                        .isEqualTo("INSTANCE_ACCESS_DENIED"));

        verify(basicService, never()).getByIdAsVO(INST_ID);
    }

    @Test
    @DisplayName("守卫拒绝时原样透出 403，不替换成别的业务码")
    void should_surface_guard_verdict_verbatim() {
        // 实例不存在与非参与人两条路径在这里是同一个入口：守卫一律给 instanceAccessDenied。
        // facade 不允许把它改写成 instanceNotFound——那正是把「是否存在」泄露出去的形状。
        doThrow(WorkflowBusinessException.instanceAccessDenied(INST_ID))
                .when(accessGuard).assertReadableWithSession(INST_ID);

        assertThatThrownBy(() -> service.getByInstId(INST_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .satisfies(e -> assertThat(((WorkflowBusinessException) e).getErrorCode())
                        .isEqualTo("INSTANCE_ACCESS_DENIED"));
        verify(basicService, never()).getByIdAsVO(anyString());
    }

    @Test
    @DisplayName("参与人正常读取，判权先执行且 VO 原样返回")
    void should_return_vo_for_participant() {
        InstInfoVO vo = mock(InstInfoVO.class);
        when(basicService.getByIdAsVO(INST_ID)).thenReturn(vo);

        assertThatCode(() -> assertThat(service.getByInstId(INST_ID)).isSameAs(vo))
                .doesNotThrowAnyException();
        verify(accessGuard).assertReadableWithSession(INST_ID);
    }
}
