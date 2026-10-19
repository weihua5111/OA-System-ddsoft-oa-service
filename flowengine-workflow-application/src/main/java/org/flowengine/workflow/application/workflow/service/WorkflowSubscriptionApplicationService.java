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
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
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
    private final WfSubscribeNotifyRepository wfSubscribeNotifyRepository;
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

    // ==================================================================================
    // 20261015-P1-7a：以下 4 个方法是把 SubscribeController 里原先直接操作
    // InstSubscribeMapper / WfSubscribeNotifyMapper 的逻辑接管过来。
    // 迁移原则是「语义逐字等价」：鉴权判断、静默返回、分页口径全部保持原样，
    // 只是把数据访问换成 domain 端口，让 api 层不再持有 Mapper。
    // ==================================================================================

    /**
     * 按订阅主键取消订阅（用于 /workflow/subscribe/cancel）。
     * <p>
     * 原 Controller 逻辑：解析 id → selectById → 校验「存在 + 属于当前用户 + 未软删除」，
     * 三项全过才真正取消；任一不过就静默返回成功（不报错，避免暴露订阅归属信息）。
     * 本方法把该判断整体接管，Controller 只需调用。
     *
     * @param subscriptionId 订阅主键
     * @param userId         当前用户ID
     * @return 真正执行了取消返回 true；未通过校验返回 false
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelBySubscriptionId(Long subscriptionId, String userId) {
        if (subscriptionId == null) {
            return false;
        }
        InstSubscribe po = instSubscribeRepository.findById(subscriptionId);
        if (po == null || !userId.equals(po.getUserId())
                || po.getDelFlag() == null || po.getDelFlag() != 0) {
            return false;
        }
        unsubscribe(po.getInstId(), userId);
        return true;
    }

    /**
     * 按订阅主键更新订阅（用于 /workflow/subscribe/update）。
     * <p>
     * 原 Controller 逻辑：selectById → 归属校验 → 若 enabled=false 则先取消订阅；
     * 否则取 type/subscribeType 更新类型。这里保持同样的优先级顺序
     * （先判 enabled，再取 type）。若既没传 enabled=false 也没传 type，则不做任何更新。
     *
     * @param subscriptionId 订阅主键
     * @param userId         当前用户ID
     * @param updateData     前端提交的更新内容（支持 enabled / type / subscribeType）
     * @return 真正执行了变更返回 true；未通过校验或无需变更返回 false
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSubscriptionById(Long subscriptionId, String userId, java.util.Map<String, Object> updateData) {
        if (subscriptionId == null) {
            return false;
        }
        InstSubscribe po = instSubscribeRepository.findById(subscriptionId);
        if (po == null || !userId.equals(po.getUserId())
                || po.getDelFlag() == null || po.getDelFlag() != 0) {
            return false;
        }

        // enabled=false 等价于「取消订阅」，优先级高于 type 变更
        Object enabled = updateData == null ? null : updateData.get("enabled");
        if (enabled instanceof Boolean && !((Boolean) enabled)) {
            unsubscribe(po.getInstId(), userId);
            return true;
        }

        Object type = updateData == null ? null : updateData.get("type");
        if (type == null && updateData != null) {
            type = updateData.get("subscribeType");
        }
        if (type == null) {
            // 无字段可改，视作空操作
            return false;
        }
        return instSubscribeRepository.updateSubscribeType(subscriptionId, String.valueOf(type)) > 0;
    }

    /**
     * 分页查询某订阅下的通知消息（用于 /workflow/subscribe/messages）。
     * <p>
     * 原 Controller 逻辑：selectBySubscribeId 取全量 → Stream 过滤 userId 归属 →
     * subList 手工分页。这里把「过滤 + 分页」搬到应用层完成，数据访问走端口。
     * <p>
     * 保留原实现的一个语义细节：分页边界用 {@code min(...)} 夹住，
     * 页码超出范围时返回空列表而不是抛异常。
     *
     * @param subscriptionId 订阅ID
     * @param userId         当前用户ID
     * @param pageNo         页码（从 1 开始）
     * @param pageSize       每页数量
     * @return 分页结果（含本页数据与总条数）
     */
    public SubscribeMessagePage getUserNotifyMessages(String subscriptionId, String userId,
                                                      int pageNo, int pageSize) {
        List<org.flowengine.workflow.domain.model.subscription.WfSubscribeNotify> all =
                wfSubscribeNotifyRepository.findBySubscribeId(subscriptionId);

        List<org.flowengine.workflow.domain.model.subscription.WfSubscribeNotify> filtered =
                all.stream().filter(it -> userId.equals(it.getUserId())).toList();

        int total = filtered.size();
        int from = Math.min((pageNo - 1) * pageSize, total);
        int to = Math.min(from + pageSize, total);
        return new SubscribeMessagePage(filtered.subList(from, to), total);
    }

    /**
     * 通知消息分页结果（仅承载本页数据与总数，供 Controller 拼装响应）。
     *
     * @param list  本页数据
     * @param total 过滤后的总条数
     */
    public record SubscribeMessagePage(
            List<org.flowengine.workflow.domain.model.subscription.WfSubscribeNotify> list,
            int total) {
    }

    /**
     * 标记订阅通知为已读（用于 /workflow/subscribe/read）。
     * <p>
     * 原 Controller 逻辑：先用 Wrapper 校验「该 notifyId 属于当前用户且未删除」，
     * 通过才调用 markAsRead。这里保持同样的两步判断。
     *
     * @param messageId 通知ID
     * @param userId    当前用户ID
     * @return 真正标记成功返回 true
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markNotifyAsRead(String messageId, String userId) {
        if (messageId == null || messageId.isBlank()) {
            return false;
        }
        if (!wfSubscribeNotifyRepository.existsByNotifyIdAndUserId(messageId, userId)) {
            return false;
        }
        return wfSubscribeNotifyRepository.markAsRead(messageId, userId) > 0;
    }
}
