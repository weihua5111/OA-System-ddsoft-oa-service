package org.flowengine.community.config;

import org.flowengine.common.idempotent.IdempotentSupport;
import org.flowengine.community.domain.service.CommunityIdempotentPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CommunityIdempotentService} 行为契约测试。
 *
 * <p>端口化（CommunityIdempotentPort）只换类型不换语义，本测试锁定委托策略位：
 * 键前缀 community:idem: 是线上在途键的一部分，TTL 与 failOpen=false（Redis 异常上抛、
 * 保不重复）都是既定口径，任何一项漂移都会作废存量 token 或放开重复提交窗口。</p>
 */
@Tag("local")
class CommunityIdempotentServiceTest {

    /** 前缀硬编码而非常量引用：键布局是被锁定的行为本身，常量改了测试必须红。 */
    private static final String PREFIX = "community:idem:";

    @Test
    void validateAndConsumeToken_firstRequest_delegatesWithPrefixAndFiveMinuteTtl() {
        IdempotentSupport support = mock(IdempotentSupport.class);
        when(support.tryAcquire(PREFIX + "vote:submit:1:2", Duration.ofMinutes(5), false)).thenReturn(true);
        CommunityIdempotentService service = new CommunityIdempotentService(support);

        assertTrue(service.validateAndConsumeToken("vote:submit:1:2"));

        verify(support).tryAcquire(PREFIX + "vote:submit:1:2", Duration.ofMinutes(5), false);
    }

    @Test
    void validateAndConsumeToken_duplicateRequest_returnsFalse() {
        IdempotentSupport support = mock(IdempotentSupport.class);
        when(support.tryAcquire(PREFIX + "weibo:publish:t", Duration.ofMinutes(5), false)).thenReturn(false);
        CommunityIdempotentService service = new CommunityIdempotentService(support);

        assertFalse(service.validateAndConsumeToken("weibo:publish:t"));
    }

    @Test
    void tryAcquire_windowSeconds_delegatesWithSecondsTtlAndFailClosed() {
        IdempotentSupport support = mock(IdempotentSupport.class);
        when(support.tryAcquire(PREFIX + "t", Duration.ofSeconds(30), false)).thenReturn(true);
        CommunityIdempotentService service = new CommunityIdempotentService(support);

        assertTrue(service.tryAcquire("t", 30));

        verify(support).tryAcquire(PREFIX + "t", Duration.ofSeconds(30), false);
    }

    @Test
    void existsToken_reflectsPeekWithoutConsuming() {
        IdempotentSupport support = mock(IdempotentSupport.class);
        when(support.peek(PREFIX + "t")).thenReturn("held", null);
        CommunityIdempotentService service = new CommunityIdempotentService(support);

        assertTrue(service.existsToken("t"));
        assertFalse(service.existsToken("t"));
    }

    @Test
    void removeToken_releasesPrefixedKey() {
        IdempotentSupport support = mock(IdempotentSupport.class);
        CommunityIdempotentService service = new CommunityIdempotentService(support);

        service.removeToken("t");

        verify(support).release(PREFIX + "t");
    }

    @Test
    void serviceIsAssignableToDomainPort() {
        CommunityIdempotentService service = new CommunityIdempotentService(mock(IdempotentSupport.class));

        assertInstanceOf(CommunityIdempotentPort.class, service);
    }
}