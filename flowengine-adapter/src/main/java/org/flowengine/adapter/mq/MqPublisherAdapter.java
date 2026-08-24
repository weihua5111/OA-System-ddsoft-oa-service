package org.flowengine.adapter.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * MQ 消息发送适配器
 *
 * 六边形架构设计：
 * - 作为次端口（输出适配器），封装消息队列发送
 * - 支持 RabbitMQ
 * - 用于异步消息通知
 *
 * 设计原则：
 * - 所有 MQ 消息发送必须通过此类
 * - 统一消息格式和序列化
 * - 支持延迟消息、定时消息
 * - 提供消息追踪能力
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Component
public class MqPublisherAdapter {

    private final RabbitTemplate rabbitTemplate;

    public MqPublisherAdapter(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * 发送消息到指定交换机和路由键
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param message 消息内容
     */
    public void send(String exchange, String routingKey, Object message) {
        log.info("MQ 发送消息，exchange: {}, routingKey: {}, message: {}",
                exchange, routingKey, message);
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message);
            log.debug("MQ 消息发送成功");
        } catch (Exception e) {
            log.error("MQ 消息发送失败，exchange: {}, routingKey: {}, error: {}",
                    exchange, routingKey, e.getMessage());
            throw new RuntimeException("MQ 消息发送失败", e);
        }
    }

    /**
     * 发送消息到指定队列
     *
     * @param queueName 队列名称
     * @param message 消息内容
     */
    public void sendToQueue(String queueName, Object message) {
        log.info("MQ 发送消息到队列，queue: {}, message: {}", queueName, message);
        try {
            rabbitTemplate.convertAndSend(queueName, message);
            log.debug("MQ 消息发送成功");
        } catch (Exception e) {
            log.error("MQ 消息发送失败，queue: {}, error: {}", queueName, e.getMessage());
            throw new RuntimeException("MQ 消息发送失败", e);
        }
    }

    /**
     * 发送延迟消息
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param message 消息内容
     * @param delayMillis 延迟毫秒数
     */
    public void sendDelay(String exchange, String routingKey, Object message, long delayMillis) {
        log.info("MQ 发送延迟消息，exchange: {}, routingKey: {}, delay: {}ms",
                exchange, routingKey, delayMillis);
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message, m -> {
                m.getMessageProperties().setHeader("x-delay", delayMillis);
                return m;
            });
            log.debug("MQ 延迟消息发送成功");
        } catch (Exception e) {
            log.error("MQ 延迟消息发送失败，exchange: {}, routingKey: {}, error: {}",
                    exchange, routingKey, e.getMessage());
            throw new RuntimeException("MQ 延迟消息发送失败", e);
        }
    }

    /**
     * 发送消息并指定消息ID（用于消息追踪）
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param message 消息内容
     * @param messageId 消息ID
     */
    public void sendWithTrace(String exchange, String routingKey, Object message, String messageId) {
        log.info("MQ 发送消息（带追踪），exchange: {}, routingKey: {}, messageId: {}",
                exchange, routingKey, messageId);
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message, m -> {
                m.getMessageProperties().setMessageId(messageId);
                m.getMessageProperties().setHeader("traceId", messageId);
                return m;
            });
            log.debug("MQ 消息发送成功，messageId: {}", messageId);
        } catch (Exception e) {
            log.error("MQ 消息发送失败，messageId: {}, error: {}", messageId, e.getMessage());
            throw new RuntimeException("MQ 消息发送失败", e);
        }
    }

    /**
     * 发送原始 Message 对象
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param message 原始消息
     */
    public void sendMessage(String exchange, String routingKey, Message message) {
        log.info("MQ 发送原始消息，exchange: {}, routingKey: {}", exchange, routingKey);
        rabbitTemplate.send(exchange, routingKey, message);
    }

    /**
     * 发送字符串消息
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param content 消息内容
     */
    public void sendString(String exchange, String routingKey, String content) {
        log.info("MQ 发送字符串消息，exchange: {}, routingKey: {}", exchange, routingKey);
        rabbitTemplate.convertAndSend(exchange, routingKey, content.getBytes(StandardCharsets.UTF_8));
    }
}