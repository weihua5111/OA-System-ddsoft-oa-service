package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.FlowSubscribeDTO;
import org.flowengine.workflow.application.workflow.dto.SubscribeResultVO;
import org.flowengine.workflow.domain.enums.SubscribeTypeEnum;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.subscription.InstSubscribe;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstSubscribeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 流程订阅应用服务
 * 提供流程实例订阅功能，流程有变化时通知订阅者
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class WorkflowSubscriptionApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowSubscriptionApplicationService.class);

    private final InstSubscribeRepository instSubscribeRepository;
    private final InstInfoRepository instInfoRepository;
    private final NotificationApplicationService notificationApplicationService;
    private final ProcessOperateLogService processOperateLogService;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 订阅流程实例
     * 对应前端 /process/flowSubscribe
     *
     * @param dto 订阅请求
     * @param userId 用户ID
     * @return 订阅结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SubscribeResultVO subscribe(FlowSubscribeDTO dto, String userId) {
        log.info("订阅流程实例: instId={}, userId={}, subscribeType={}",
                dto.getInstId(), userId, dto.getSubscribeType());

        InstInfo instInfo = instInfoRepository.findByInstId(dto.getInstId()).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + dto.getInstId());
        }

        // 检查是否已订阅
        int exists = instSubscribeRepository.existsByUserAndInst(dto.getInstId(), userId);
        if (exists > 0) {
            // 已订阅，更新订阅类型
            String subscribeType = normalizeSubscribeType(dto.getSubscribeType());
            updateSubscription(dto.getInstId(), userId, subscribeType, dto.getExpireTime());
            return new SubscribeResultVO(true, "订阅已更新", subscribeType, dto.getExpireTime());
        }

        // 创建新订阅
        InstSubscribe subscription = new InstSubscribe();
        subscription.setInstId(dto.getInstId());
        subscription.setUserId(userId);
        subscription.setSubscribeType(normalizeSubscribeType(dto.getSubscribeType()));
        subscription.setSubscribeTime(LocalDateTime.now());
        subscription.setCreateTime(LocalDateTime.now());
        subscription.setDelFlag(0);

        if (dto.getExpireTime() != null && !dto.getExpireTime().isBlank()) {
            try {
                subscription.setExpireTime(LocalDateTime.parse(dto.getExpireTime(), DATE_FORMATTER));
            } catch (Exception e) {
                log.warn("订阅过期时间解析失败: {}", dto.getExpireTime());
            }
        } else {
            // 默认过期时间：流程结束后30天
            LocalDateTime expireTime = instInfo.getStartime() != null
                    ? instInfo.getStartime().plusDays(30)
                    : LocalDateTime.now().plusDays(30);
            subscription.setExpireTime(expireTime);
        }

        subscription = instSubscribeRepository.insert(subscription);

        log.info("订阅成功: instId={}, userId={}", dto.getInstId(), userId);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    dto.getInstId(), null, null,
                    "SUBSCRIBE",
                    userId, userId,
                    "订阅流程（类型：" + subscription.getSubscribeType() + "）",
                    null, null, null,
                    String.format("{\"subscribeType\":\"%s\"}", subscription.getSubscribeType()));
        } catch (Exception logErr) {
            log.warn("[订阅] 操作日志写入失败（不影响订阅）: instId={}, err={}", dto.getInstId(), logErr.getMessage());
        }

        return new SubscribeResultVO(true, "订阅成功",
                subscription.getSubscribeType(),
                subscription.getExpireTime() != null
                        ? subscription.getExpireTime().format(DATE_FORMATTER)
                        : null);
    }

    /**
     * 取消订阅流程实例
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 取消结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unsubscribe(String instId, String userId) {
        log.info("取消订阅: instId={}, userId={}", instId, userId);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "UNSUBSCRIBE",
                    userId, userId,
                    "取消订阅流程",
                    null, null, null, "{}");
        } catch (Exception logErr) {
            log.warn("[取消订阅] 操作日志写入失败（不影响取消）: instId={}, err={}", instId, logErr.getMessage());
        }

        int result = instSubscribeRepository.unsubscribe(instId, userId);
        log.info("取消订阅结果: result={}", result);
        return result > 0;
    }

    /**
     * 更新订阅
     */
    private void updateSubscription(String instId, String userId, String subscribeType, String expireTime) {
        instSubscribeRepository.updateExpireTime(instId, userId,
                expireTime != null && !expireTime.isBlank()
                        ? LocalDateTime.parse(expireTime, DATE_FORMATTER)
                        : LocalDateTime.now().plusDays(30));
    }

    /**
     * 标准化订阅类型
     */
    private String normalizeSubscribeType(String subscribeType) {
        if (subscribeType == null || subscribeType.isBlank()) {
            return SubscribeTypeEnum.PROCESS_INST.getCode();
        }
        for (SubscribeTypeEnum type : SubscribeTypeEnum.values()) {
            if (type.getCode().equalsIgnoreCase(subscribeType)) {
                return type.getCode();
            }
        }
        return SubscribeTypeEnum.PROCESS_INST.getCode();
    }

    /**
     * 获取用户的订阅列表
     */
    public List<InstSubscribe> getUserSubscriptions(String userId, int offset, int limit) {
        log.info("获取用户订阅列表: userId={}, offset={}, limit={}", userId, offset, limit);
        return instSubscribeRepository.selectByUserId(userId, offset, limit);
    }

    /**
     * 获取实例的订阅者列表
     */
    public List<InstSubscribe> getInstanceSubscribers(String instId) {
        log.info("获取实例订阅者列表: instId={}", instId);
        return instSubscribeRepository.selectByInstId(instId);
    }

    /**
     * 统计用户订阅数量
     */
    public int countUserSubscriptions(String userId) {
        return instSubscribeRepository.countByUser(userId);
    }

    /**
     * 检查是否已订阅
     */
    public boolean isSubscribed(String instId, String userId) {
        return instSubscribeRepository.existsByUserAndInst(instId, userId) > 0;
    }

    /**
     * 清理过期订阅
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanExpiredSubscriptions() {
        log.info("清理过期订阅");
        int count = instSubscribeRepository.deleteExpired(LocalDateTime.now());
        log.info("清理过期订阅完成: count={}", count);
        return count;
    }

    /**
     * 通知订阅者流程变更
     * 由流程状态变更事件触发
     */
    public void notifySubscribers(String instId, String eventType, String eventContent) {
        log.info("通知订阅者: instId={}, eventType={}", instId, eventType);
        List<InstSubscribe> subscribers = instSubscribeRepository.selectByInstId(instId);

        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        String title = "流程动作通知: " + (instInfo != null ? instInfo.getName() : "流程");
        String content = "【" + eventType + "】" + eventContent;

        for (InstSubscribe subscriber : subscribers) {
            // 根据订阅类型过滤通知
            if (shouldNotify(subscriber.getSubscribeType(), eventType)) {
                notificationApplicationService.sendNotification(
                        subscriber.getUserId(), title, content, "SUBSCRIPTION");
            }
        }
    }

    /**
     * 判断是否应该发送通知
     */
    private boolean shouldNotify(String subscribeType, String eventType) {
        if (SubscribeTypeEnum.PROCESS_INST.getCode().equalsIgnoreCase(subscribeType)) {
            return true;
        }
        if (SubscribeTypeEnum.PROCESS_DEF.getCode().equalsIgnoreCase(subscribeType)) {
            return true;
        }
        return false;
    }
}
