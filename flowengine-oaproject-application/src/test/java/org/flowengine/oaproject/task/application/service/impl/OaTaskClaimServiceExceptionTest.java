package org.flowengine.oaproject.task.application.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.domain.repository.CollabTaskClaimStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSkillTagStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 业务校验失败必须抛 ServiceException，才能被 GlobalExceptionHandler 的专属分支
 * 转成带原因的业务响应。抛 MybatisPlusException 会落到 RuntimeException 兜底：
 * 用户只看到「系统错误」，且每次正常校验失败都多一条 ERROR 全堆栈，
 * 违反 ADR-0007 §5 的 WARN 口径。
 *
 * <p>不启动 Spring、不连库（ADR-0006 §5）。
 *
 * <p>{@code @Tag("local")} 是必须的：根 pom 用 {@code <groups>${test.groups}</groups>}
 * 做 JUnit5 标签过滤（默认 {@code local,dev}，ci profile 再加 {@code ci}），
 * 无标签的测试在任何 profile 下都不会执行 —— 绿灯会是假的。
 */
@Tag("local")
class OaTaskClaimServiceExceptionTest {

    @Test
    void claim_whenPoolEntryMissing_shouldThrowServiceException() {
        CollabTaskClaimStorePort claimPort = mock(CollabTaskClaimStorePort.class);
        CollabTaskSkillTagStorePort skillPort = mock(CollabTaskSkillTagStorePort.class);
        CollabTaskStorePort taskPort = mock(CollabTaskStorePort.class);
        when(claimPort.selectById(404L)).thenReturn(null);

        OaTaskClaimServiceImpl service = new OaTaskClaimServiceImpl(claimPort, skillPort, taskPort);

        assertThrows(ServiceException.class, () -> service.claim(404L, 1L, "tester"));
    }
}