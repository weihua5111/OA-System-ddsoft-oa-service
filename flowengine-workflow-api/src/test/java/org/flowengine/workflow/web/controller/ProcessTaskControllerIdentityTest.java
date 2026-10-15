package org.flowengine.workflow.web.controller;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskActionDTO;
import org.flowengine.workflow.application.workflow.service.ProcessTaskApplicationService;
import org.flowengine.workflow.application.workflow.vo.ProcTaskVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ProcessTaskController 身份来源回归测试。
 *
 * <p>20261015-chenweihua：覆盖两轮整改的锁点 ——
 * ① 身份只能来自认证上下文，客户端无法再通过 assignee/userId 参数指定他人；
 * ② 身份口径是<b>数字用户主键</b>而非 {@code sys_user:N} 登录标识，
 * 否则一次签收就会把错误格式写进 Flowable 与 fe_wf_task.assignee 并被监听器扩散。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessTaskController 身份来源")
@Tag("dev")
class ProcessTaskControllerIdentityTest {

    @Mock
    private ProcessTaskApplicationService processTaskApplicationService;

    @InjectMocks
    private ProcessTaskController controller;

    @Test
    @DisplayName("未登录时取办人为 null，不把 null 直接交给签收服务")
    void should_returnNullUserWhenNotLoggedIn() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(null);

            assertThatThrownBy(() -> controller.claim("task-1"))
                    .hasMessageContaining("重新登录");

            verify(processTaskApplicationService, never()).claim(anyString(), any());
        }
    }

    @Test
    @DisplayName("签收时传给服务的是数字用户主键，不是 sys_user:N 登录标识")
    void should_passNumericUserIdToClaim() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(2L);

            controller.claim("task-1");

            verify(processTaskApplicationService, times(1)).claim("task-1", "2");
        }
    }

    @Test
    @DisplayName("查询待办时用的是同一个数字主键口径")
    void should_useNumericUserIdForTodoQuery() {
        when(processTaskApplicationService.getTodoTasks(anyString())).thenReturn(List.<ProcTaskVO>of());

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(2L);

            controller.getTodoTasks();

            verify(processTaskApplicationService, times(1)).getTodoTasks("2");
        }
    }

    @Test
    @DisplayName("完成任务用认证身份，且该身份不再来自任何请求参数")
    void should_completeWithAuthenticatedIdentity() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(2L);

            ProcessTaskActionDTO dto = new ProcessTaskActionDTO();
            dto.setTaskId("task-1");
            controller.complete(dto);

            verify(processTaskApplicationService, times(1)).complete(dto, "2");
        }
    }
}
