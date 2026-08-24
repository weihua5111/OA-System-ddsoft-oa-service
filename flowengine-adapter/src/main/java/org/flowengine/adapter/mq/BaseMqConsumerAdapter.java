package org.flowengine.adapter.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MQ 消息消费适配器基类
 *
 * 六边形架构设计：
 * - 作为主端口（输入适配器），处理 MQ 消息消费
 * - 简化消息监听器实现
 * - 提供统一的异常处理和日志记录
 *
 * 使用方式：
 * ```java
 * @Component
 * public class UserEventListener extends MqConsumerAdapter {
 *
 *     @Override
 *     protected String getQueueName() {
 *         return "user.events";
 *     }
 *
 *     @Override
 *     protected void handleMessage(Object message) {
 *         // 业务处理逻辑
 *     }
 * }
 * ```
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Component
public abstract class BaseMqConsumerAdapter {

    /**
     * 消息处理映射表（用于反射调用）
     */
    private static final Map<String, Method> HANDLERS = new ConcurrentHashMap<>();

    /**
     * 获取队列名称（子类实现）
     *
     * @return 队列名称
     */
    protected abstract String getQueueName();

    /**
     * 获取交换机名称（可选）
     *
     * @return 交换机名称
     */
    protected String getExchangeName() {
        return null;
    }

    /**
     * 获取路由键（可选）
     *
     * @return 路由键
     */
    protected String getRoutingKey() {
        return "#";
    }

    /**
     * 消息处理方法（子类实现）
     *
     * @param message 消息内容
     */
    protected abstract void handleMessage(Object message);

    /**
     * 前置处理（可选）
     *
     * @param message 消息内容
     * @return true=继续处理，false=跳过
     */
    protected boolean preHandle(Object message) {
        return true;
    }

    /**
     * 后置处理（可选）
     *
     * @param message 消息内容
     */
    protected void postHandle(Object message) {
        // 默认空实现
    }

    /**
     * 异常处理（可选）
     *
     * @param message 消息内容
     * @param e 异常
     */
    protected void handleException(Object message, Exception e) {
        log.error("MQ 消息处理异常，queue: {}, error: {}", getQueueName(), e.getMessage());
    }

    /**
     * 消息监听方法
     * 使用 @RabbitListener 注解
     *
     * @param message 消息内容
     */
    @RabbitListener(queues = "#{__Bean.getQueueName()}")
    public void onMessage(Object message) {
        String queueName = getQueueName();
        log.debug("MQ 收到消息，queue: {}, message: {}", queueName, message);

        if (!preHandle(message)) {
            log.debug("MQ 消息跳过，queue: {}", queueName);
            return;
        }

        try {
            handleMessage(message);
            postHandle(message);
            log.debug("MQ 消息处理成功，queue: {}", queueName);
        } catch (Exception e) {
            handleException(message, e);
        }
    }
}