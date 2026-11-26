package org.flowengine.answer.api.web;

import org.flowengine.answer.application.service.BountyApplicationService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 悬赏控制器 deadline 解析测试（Task 10）。
 * 20261126-chenweihua：brief 钉死 deadline 字符串 yyyy-MM-dd HH:mm:ss 由 Controller 解析，
 * 格式错抛 ServiceException（不让 DateTimeParseException 裸奔成 500）。
 * LoginHelper 静态 mock（照 avue 先例），不触 Sa-Token 容器。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("悬赏控制器 deadline 解析")
class BountyControllerTest {

    @Mock
    private BountyApplicationService bountyApplicationService;

    private static final Long USER = 9L;

    @Test
    @DisplayName("合法 deadline 解析为 LocalDateTime 透传服务（points/qid/当前用户一并转发）")
    void validDeadlineParsedAndForwarded() {
        BountyController controller = new BountyController(bountyApplicationService);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(USER);
            login.when(LoginHelper::getUsername).thenReturn("张三");

            controller.setBounty("501", 30, "2026-12-01 10:00:00");

            verify(bountyApplicationService).setBounty(501L, 30,
                    LocalDateTime.of(2026, 12, 1, 10, 0, 0), USER, "张三");
        }
    }

    @Test
    @DisplayName("格式错/空 deadline 抛 ServiceException，零服务调用")
    void invalidDeadlineThrows() {
        BountyController controller = new BountyController(bountyApplicationService);

        ServiceException e = assertThrows(ServiceException.class,
                () -> controller.setBounty("501", 30, "2026-12-01"));
        assertEquals("悬赏截止时间格式不正确，应为 yyyy-MM-dd HH:mm:ss", e.getMessage());
        assertThrows(ServiceException.class, () -> controller.setBounty("501", 30, "not-a-date"));
        assertThrows(ServiceException.class, () -> controller.setBounty("501", 30, null));
        verifyNoInteractions(bountyApplicationService);
    }

    @Test
    @DisplayName("points 空抛 ServiceException，零服务调用")
    void nullPointsThrows() {
        BountyController controller = new BountyController(bountyApplicationService);

        assertThrows(ServiceException.class,
                () -> controller.setBounty("501", null, "2026-12-01 10:00:00"));
        verifyNoInteractions(bountyApplicationService);
    }
}
