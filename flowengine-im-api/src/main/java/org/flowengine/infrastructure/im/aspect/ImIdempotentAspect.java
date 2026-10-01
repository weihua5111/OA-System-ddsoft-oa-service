package org.flowengine.infrastructure.im.aspect;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.infrastructure.im.annotation.ImIdempotent;
import org.flowengine.infrastructure.im.exception.ImIdempotentException;
import org.flowengine.infrastructure.im.config.ImIdempotencyService;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * IM模块幂等性切面 - 防止重复操作
 * <p>
 * 使用AOP拦截带有@ImIdempotent注解的方法，实现接口幂等性
 * <p>
 * <b>执行流程：</b>
 * <ol>
 *   <li>解析SpEL表达式获取幂等性Key</li>
 *   <li>调用IdempotentService.tryAcquire尝试获取锁</li>
 *   <li>获取失败则抛出ImIdempotentException</li>
 *   <li>获取成功则执行业务方法</li>
 *   <li>执行成功根据deleteOnSuccess决定是否删除Key</li>
 *   <li>执行异常则保留Key，等待过期后自动删除</li>
 * </ol>
 *
 * <b>监控指标：</b>
 * <ul>
 *   <li>SpEL表达式解析失败次数</li>
 *   <li>幂等性Key获取成功/失败次数</li>
 *   <li>业务方法执行时间统计</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 * @see ImIdempotent
 * @see ImIdempotencyService
 * @note 20260401-陈伟华-新增，基于Redis的幂等性控制
 */
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class ImIdempotentAspect {

    private final ImIdempotencyService idempotencyService;

    private final SpelExpressionParser parser = new SpelExpressionParser();

    /**
     * 拦截带有@ImIdempotent注解的方法，实现幂等性控制
     *
     * @param point 切点信息
     * @param imIdempotent 幂等性注解
     * @return 业务方法执行结果
     * @throws ImIdempotentException 幂等性冲突异常
     */
    @Around("@annotation(imIdempotent)")
    public Object around(ProceedingJoinPoint point, ImIdempotent imIdempotent) throws Throwable {
        long startTime = System.currentTimeMillis();

        // Step 1: 解析SpEL表达式获取Key
        String key = evaluateKey(imIdempotent.key(), point);
        long expireSeconds = imIdempotent.expireSeconds();

        log.debug("[IM-Idempotent-Aspect] 尝试获取幂等性锁， key={}, expire={}s", key, expireSeconds);

        // Step 2: 尝试获取幂等性锁
        if (!idempotencyService.tryAcquire(key, expireSeconds)) {
            log.warn("[IM-Idempotent-Aspect] 幂等性锁获取失败， key={}, expire={}s, message={}",
                    key, expireSeconds, imIdempotent.message());
            throw new ImIdempotentException(
                    String.format("幂等性冲突: %s, key=%s, expire=%ds", imIdempotent.message(), key, expireSeconds)
            );
        }

        try {
            // Step 3: 执行目标方法
            Object result = point.proceed();

            // Step 4: 执行成功后根据配置决定是否删除Key
            if (imIdempotent.deleteOnSuccess()) {
                idempotencyService.release(key);
                log.debug("[IM-Idempotent-Aspect] 执行成功并删除幂等性Key， key={}, duration={}ms",
                        key, System.currentTimeMillis() - startTime);
            } else {
                log.debug("[IM-Idempotent-Aspect] 执行成功保留幂等性Key， key={}, duration={}ms",
                        key, System.currentTimeMillis() - startTime);
            }

            return result;
        } catch (Throwable e) {
            // Step 5: 执行异常时保留Key，等待过期后自动删除
            log.debug("[IM-Idempotent-Aspect] 执行异常保留幂等性Key， key={}, error={}",
                    key, e.getMessage());
            throw e;
        }
    }

    /**
     * 解析SpEL表达式获取幂等性Key
     * <p>
     * 支持从方法参数中提取值，支持嵌套属性访问
     * <p>
     * 配置示例：
     * <ul>
     *   <li>消息去重：{@code "'msg:' + #fromId + ':' + #toId"}</li>
     *   <li>会话操作：获取方法的参数对象的属性作为Key</li>
     * </ul>
     *
     * @param keyExpression SpEL表达式
     * @param point 切点信息
     * @return 解析后的Key值
     */
    private String evaluateKey(String keyExpression, ProceedingJoinPoint point) {
        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        Object[] args = point.getArgs();
        String[] paramNames = signature.getParameterNames();

        // 构建SpEL上下文
        EvaluationContext context = new StandardEvaluationContext();
        if (paramNames != null) {
            for (int i = 0; i < paramNames.length; i++) {
                ((StandardEvaluationContext) context).setVariable(paramNames[i], args[i]);
            }
        } else {
            // 如果参数名不可用，使用arg0, arg1等作为变量名
            for (int i = 0; i < args.length; i++) {
                ((StandardEvaluationContext) context).setVariable("arg" + i, args[i]);
            }
        }

        // 解析SpEL表达式获取Key
        try {
            Expression expression = parser.parseExpression(keyExpression);
            return expression.getValue(context, String.class);
        } catch (EvaluationException e) {
            log.error("[IM-Idempotent-Aspect] SpEL表达式解析失败， expression={}, error={}",
                    keyExpression, e.getMessage(), e);
            throw new IllegalArgumentException("幂等性Key解析失败: " + keyExpression, e);
        } catch (org.springframework.expression.ParseException e) {
            log.error("[IM-Idempotent-Aspect] SpEL表达式语法错误， expression={}, error={}",
                    keyExpression, e.getMessage(), e);
            throw new IllegalArgumentException("幂等性Key语法错误: " + keyExpression, e);
        } catch (Exception e) {
            log.error("[IM-Idempotent-Aspect] SpEL表达式执行异常， expression={}, error={}",
                    keyExpression, e.getMessage(), e);
            throw new IllegalArgumentException("幂等性Key执行异常: " + keyExpression, e);
        }
    }
}
