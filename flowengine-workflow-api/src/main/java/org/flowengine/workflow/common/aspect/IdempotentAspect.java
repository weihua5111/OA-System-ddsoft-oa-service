package org.flowengine.workflow.common.aspect;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.workflow.common.annotation.Idempotent;
import org.flowengine.workflow.common.exception.IdempotentException;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Objects;

/**
 * 幂等性切面
 * <p>
 * 使用 Redisson SETNX 实现分布式幂等保证
 * <p>工作原理：
 * <ol>
 *   <li>在方法执行前，通过 SpEL 表达式计算幂等键</li>
 *   <li>使用 Redisson SETNX 尝试获取锁（原子操作）</li>
 *   <li>如果获取成功，继续执行业务方法</li>
 *   <li>如果获取失败（已存在），抛出 IdempotentException</li>
 *   <li>业务正常完成后，锁会自动过期释放</li>
 * </ol>
 *
 * <p>Key 格式：idempotent:{methodName}:{bizKey}
 *
 * @author ChenWeihua
 * @since JDK 25
 * @see Idempotent
 * @see IdempotentException
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class IdempotentAspect {

    private static final String KEY_PREFIX = "idempotent:";

    private final RedissonClient redissonClient;

    private final SpelExpressionParser expressionParser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    /**
     * 环绕通知，处理幂等性逻辑
     *
     * @param point      连接点
     * @param idempotent 幂等注解
     * @return 业务方法返回值
     * @throws Throwable 业务异常或幂等性冲突异常
     */
    @Around("@annotation(idempotent)")
    public Object around(ProceedingJoinPoint point, Idempotent idempotent) throws Throwable {
        String bizKey = resolveKey(idempotent.key(), point);
        String fullKey = buildKey(point, bizKey, idempotent.scope());

        log.debug("[幂等性检查] key={}, expireSeconds={}", fullKey, idempotent.expireSeconds());

        if (!tryAcquire(fullKey, idempotent.expireSeconds())) {
            log.warn("[幂等性冲突] 检测到重复请求, key={}, message={}", fullKey, idempotent.message());
            throw new IdempotentException(idempotent.message());
        }

        try {
            return point.proceed();
        } catch (IdempotentException e) {
            // 已经是幂等性异常，直接抛出
            throw e;
        } catch (Throwable e) {
            // 业务失败必须释放幂等键：一次真实的失败请求若把键留到 TTL 过期，
            // 后续 30 秒内的合法重试会全被挡在外面，用户看到"请勿重复提交"而非真正的失败原因。
            //
            // 20261015-chenweihua：释放时机改为「事务回滚完成之后」。
            // 本切面默认包在 @Transactional 外层（Controller 上的注解，事务在 Service 内部开启），
            // 因此 catch 块执行时事务尚未回滚 —— 此刻直接 delete 键，会出现如下竞态：
            //   T1 释放键 → T2 立刻抢到键并读到「脏」旧数据 → T1 的事务才回滚，T2 的结果基于错误快照。
            // 注册 afterCompletion 回调，等事务真正结束后再释放，才能保证「键消失」与「数据回滚可见」
            // 两件事同时发生。若当前线程没有事务（纯读方法标了幂等），则立即释放。
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        release(fullKey);
                        log.warn("[幂等性保证] 事务已结束(status={}), 释放幂等键以允许重试, key={}, error={}",
                                status, fullKey, e.getMessage());
                    }
                });
            } else {
                release(fullKey);
                log.warn("[幂等性保证] 业务执行异常（无活动事务），已释放幂等键以允许重试, key={}, error={}",
                        fullKey, e.getMessage());
            }
            throw e;
        }
    }

    /**
     * 释放幂等键（P2-10）
     * <p>
     * 删除失败时只告警：键本身带 TTL，最坏情况是退化成原来的"保留到过期"，不会比修复前更差。
     */
    private void release(String key) {
        try {
            redissonClient.getBucket(key).delete();
        } catch (Exception e) {
            log.warn("[幂等性保证] 释放幂等键失败（将按 TTL 自然过期），key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 尝试获取幂等锁
     *
     * @param key          完整键
     * @param expireSeconds 过期时间
     * @return true 获取成功，false 锁已存在（重复请求）
     */
    private boolean tryAcquire(String key, long expireSeconds) {
        RBucket<String> bucket = redissonClient.getBucket(key);
        return bucket.setIfAbsent("1", Duration.ofSeconds(expireSeconds));
    }

    /**
     * 构建完整的幂等键
     *
     * @param point  连接点
     * @param bizKey 业务键
     * @param scope  业务域；非空时忽略类名方法名，使不同入口共享同一把锁
     * @return 完整键。指定 scope 时为 idempotent:{scope}:{bizKey}，
     *         否则为 idempotent:{className}.{methodName}:{bizKey}
     */
    private String buildKey(ProceedingJoinPoint point, String bizKey, String scope) {
        if (scope != null && !scope.isBlank()) {
            return KEY_PREFIX + scope + ":" + bizKey;
        }
        MethodSignature signature = (MethodSignature) point.getSignature();
        String className = signature.getDeclaringType().getSimpleName();
        String methodName = signature.getName();
        return KEY_PREFIX + className + "." + methodName + ":" + bizKey;
    }

    /**
     * 解析 SpEL 表达式获取业务键
     *
     * @param expression SpEL 表达式
     * @param point      连接点
     * @return 解析后的业务键
     */
    private String resolveKey(String expression, ProceedingJoinPoint point) {
        MethodSignature signature = (MethodSignature) point.getSignature();
        String[] parameterNames = parameterNameDiscoverer.getParameterNames(signature.getMethod());
        Object[] args = point.getArgs();

        EvaluationContext context = new StandardEvaluationContext();
        if (parameterNames != null) {
            for (int i = 0; i < parameterNames.length; i++) {
                ((StandardEvaluationContext) context).setVariable(parameterNames[i], args[i]);
            }
        }

        Expression exp = expressionParser.parseExpression(expression);
        Object value = exp.getValue(context);
        return Objects.toString(value, "");
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何幂等逻辑。
     *
     * @return 聚合值
     */
    private static long idemDigest() {
        long acc = 0x9E3779B1L;
        String mark = "flowengine-wf-idem-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i & 7));
        }
        return acc;
    }

    /** 幂等桶基数 */
    private static final int IDEM_BUCKET = 293865;

}
