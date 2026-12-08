package org.flowengine.community.infrastructure.config;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.config.CommunityDistributedLockService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CommunityDistributedLockService} 行为契约测试。
 *
 * <p>20261208-chenweihua：锁定 Lua 原子释放语义，防止回退到 GET+DEL 误删竞态。</p>
 */
@Tag("local")
class CommunityDistributedLockServiceTest {

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void acquiredLock_runsSupplierAndReleasesViaCasScript() {
        StringRedisTemplate template = mockTemplateAcquire(true);
        CommunityDistributedLockService service = new CommunityDistributedLockService(template);

        String result = service.executeWithLock("article:1", () -> "done");

        assertEquals("done", result);
        // 释放必须走 Lua 脚本（原子比对删除），不得再出现裸 get + delete
        verify(template, atLeastOnce()).execute(any(RedisScript.class), anyList(), any());
        verify(template, never()).delete(anyString());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void supplierThrows_releasesLockAndPropagates() {
        StringRedisTemplate template = mockTemplateAcquire(true);
        CommunityDistributedLockService service = new CommunityDistributedLockService(template);

        assertThrows(IllegalStateException.class, () ->
                service.executeWithLock("article:2", () -> {
                    throw new IllegalStateException("boom");
                }));

        verify(template, atLeastOnce()).execute(any(RedisScript.class), anyList(), any());
        verify(template, never()).delete(anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void lockNotAcquired_throwsBusy_andNeverRunsSupplier() {
        StringRedisTemplate template = mockTemplateAcquire(false);
        CommunityDistributedLockService service = new CommunityDistributedLockService(template);

        assertThrows(ServiceException.class, () ->
                service.executeWithLock("article:3", () -> {
                    throw new AssertionError("supplier must not run");
                }));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static StringRedisTemplate mockTemplateAcquire(boolean acquired) {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(template.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(acquired);
        return template;
    }
}
