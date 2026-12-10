package org.flowengine.common.idempotent.aspectj;

import org.flowengine.common.idempotent.IdempotentSupport;
import org.flowengine.common.idempotent.annotation.Idempotent;
import org.flowengine.common.idempotent.exception.IdempotentException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 幂等切面测试。
 *
 * <p>锁三件事：键格式（决定跨入口能否共享同一把锁）、失败时必须释放、
 * 以及释放要推迟到事务真正结束（收敛过程中这段最容易被「简化」掉）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class IdempotentAspectTest {

    @Mock
    private IdempotentSupport idempotentSupport;

    @Mock
    private ProceedingJoinPoint point;

    @Mock
    private MethodSignature signature;

    private IdempotentAspect aspect;

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        aspect = new IdempotentAspect(idempotentSupport);
        when(point.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(Sample.class.getMethod("submit", String.class));
        // lenient：指定 scope 时不走「类名.方法名」兜底分键，这两条桩不会被触达
        lenient().when(signature.getDeclaringType()).thenReturn((Class) Sample.class);
        lenient().when(signature.getName()).thenReturn("submit");
        when(point.getArgs()).thenReturn(new Object[]{"biz-1"});
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /** 键格式是契约的一部分：scope 为空时按 类名.方法名 分键。 */
    @Test
    void keyFallsBackToClassAndMethod() throws Throwable {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(true);
        aspect.around(point, annotation("", 30));
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(idempotentSupport).tryAcquire(key.capture(), eq(Duration.ofSeconds(30)), eq(false));
        assertEquals("idempotent:Sample.submit:biz-1", key.getValue());
    }

    /**
     * 指定 scope 后不同入口共用一把锁。这是修「完成任务有两个 Controller、
     * 同一 taskId 被处理两次」时加的能力，退化回按方法分键就会重新引入该缺陷。
     */
    @Test
    void scopeSharesLockAcrossEntryPoints() throws Throwable {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(true);
        aspect.around(point, annotation("task-complete", 30));
        verify(idempotentSupport).tryAcquire(eq("idempotent:task-complete:biz-1"),
                eq(Duration.ofSeconds(30)), eq(false));
    }

    @Test
    void duplicateRequestRejectedWithoutRunningBusiness() throws Throwable {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(false);
        assertThrows(IdempotentException.class, () -> aspect.around(point, annotation("", 30)));
        verify(point, never()).proceed();
    }

    /**
     * 切面必须显式要求 fail-open=false：标了幂等的都是提交/办理这类不允许重复执行的写操作，
     * Redis 抖动时应当报错而不是放行。
     */
    @Test
    void alwaysRequestsFailClosedPolicy() throws Throwable {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(true);
        aspect.around(point, annotation("", 30));
        verify(idempotentSupport).tryAcquire(anyString(), any(Duration.class), eq(false));
    }

    /** 无事务时业务异常要立刻释放，否则合法重试会被挡到 TTL 过期。 */
    @Test
    void businessFailureReleasesKeyImmediately() throws Throwable {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(true);
        IllegalStateException boom = new IllegalStateException("db down");
        when(point.proceed()).thenThrow(boom);

        assertThrows(IllegalStateException.class, () -> aspect.around(point, annotation("", 30)));
        verify(idempotentSupport).release("idempotent:Sample.submit:biz-1");
    }

    /**
     * 有事务时不能当场删键：T1 删键 → T2 抢到键读到未回滚的旧数据 → T1 才回滚，
     * T2 的结果就建立在错误快照上。这里断言释放动作挂在事务回调上而不是同步执行。
     */
    @Test
    void businessFailureInsideTransactionDefersRelease() throws Throwable {
        TransactionSynchronizationManager.initSynchronization();
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(true);
        when(point.proceed()).thenThrow(new IllegalStateException("rollback me"));

        assertThrows(IllegalStateException.class, () -> aspect.around(point, annotation("", 30)));
        verify(idempotentSupport, never()).release(anyString());

        var syncs = TransactionSynchronizationManager.getSynchronizations();
        assertEquals(1, syncs.size(), "应当且只应当挂一个事务回调");
        syncs.get(0).afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        verify(idempotentSupport).release("idempotent:Sample.submit:biz-1");
    }

    /** 成功路径不释放：键要留到 TTL 过期，才能挡住成功之后的重复点击。 */
    @Test
    void successKeepsKeyUntilExpiry() throws Throwable {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean())).thenReturn(true);
        Object sentinel = new Object();
        when(point.proceed()).thenReturn(sentinel);

        assertSame(sentinel, aspect.around(point, annotation("", 30)));
        verify(idempotentSupport, never()).release(anyString());
    }

    private static Idempotent annotation(String scope, long seconds) {
        return new Idempotent() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return Idempotent.class;
            }

            @Override
            public String key() {
                return "#arg0";
            }

            @Override
            public String scope() {
                return scope;
            }

            @Override
            public long expireSeconds() {
                return seconds;
            }

            @Override
            public String message() {
                return "请求已处理，请勿重复提交";
            }
        };
    }

    /** 被切方法样例：参数名供 SpEL 解析。 */
    static class Sample {
        public void submit(String arg0) {
            // 测试载体，无行为
        }
    }
}