package org.flowengine.infrastructure.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.service.ImMessageRetryService;
import org.flowengine.infrastructure.im.service.ImMessageRetryService.ImMessageRetryHandler;
import org.flowengine.infrastructure.im.service.ImMessageRetryService.MessageRetryPayload;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * IM消息重试处理器默认实现
 * <p>
 * 负责执行消息重试的实际逻辑
 *
 * @author 陈伟华
 * @note 20260807-新增，默认重试处理器实现
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
@RequiredArgsConstructor
public class ImMessageRetryHandlerImpl implements ImMessageRetryHandler {

    private final ImStreamProducerService streamProducer;

    @Override
    public boolean handleRetry(MessageRetryPayload payload) {
        try {
            log.info("[IM-RetryHandler] 执行消息重试: msgId={}, toUserId={}, retryCount={}",
                    payload.getMsgId(), payload.getToUserId(), payload.getRetryCount());

            // 尝试重新推送消息到目标用户
            streamProducer.pushMessage(payload.getToUserId(), payload.getMsgId(), payload.getContent());

            log.info("[IM-RetryHandler] 消息重试推送成功: msgId={}, toUserId={}",
                    payload.getMsgId(), payload.getToUserId());
            return true;

        } catch (Exception e) {
            log.error("[IM-RetryHandler] 消息重试推送失败: msgId={}, error={}",
                    payload.getMsgId(), e.getMessage(), e);
            return false;
        }
    }
}
