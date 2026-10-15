package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 消息通知应用服务
 * 对应oa-jees…系统 SendMsgComponent 的核心逻辑
 *
 * 功能覆盖:
 * - 催办消息发送
 * - 抄送消息发送
 * - 退回消息发送
 * - 待办消息发送
 */
@Service
@RequiredArgsConstructor
public class SendMsgApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SendMsgApplicationService.class);

    // ==================== 依赖注入 ====================

    private final InstInfoRepository instInfoRepository;
    private final InstCcRepository instCcRepository;
    private final InstUrgeRepository instUrgeRepository;

    /**
     * 消息异步发送服务。
     * 催办/抄送/退回/待办四个入口都必须走这个 Bean 而不是 {@code this.xxxAsync()} —— 同类内部调用
     * 会绕过 Spring AOP 代理，{@code @Async} 不生效，50 人抄送会退化成主线程的 50 次串行发送。
     */
    private final WorkflowMsgAsyncService msgAsyncService;

    // ==================== 催办消息 ====================

    /**
     * 发送催办消息
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param userIds  催办的用户ID列表
     * @param message  催办消息内容
     * @param operator 操作人ID
     * @return 发送结果
     */
    public SendResult sendUrgeMsg(String instId, String stepId, List<String> userIds,
                                  String message, String operator) {
        log.info("发送催办消息: instId={}, stepId={}, userCount={}, operator={}",
                instId, stepId, userIds != null ? userIds.size() : 0, operator);

        if (userIds == null || userIds.isEmpty()) {
            return SendResult.fail("催办用户列表为空");
        }

        // 获取流程实例信息
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            return SendResult.fail("流程实例不存在: " + instId);
        }

        // 记录催办日志
        saveUrgeLog(instId, stepId, userIds, message, operator);

        // 异步发送消息
        msgAsyncService.sendUrgeMsgAsync(instId, stepId, userIds, message, instInfo);

        return SendResult.success("催办消息发送成功", userIds.size());
    }

    /**
     * 单用户催办
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param userId   被催办的用户ID
     * @param message  催办消息
     * @param operator 操作人ID
     * @return 发送结果
     */
    public SendResult sendSingleUrgeMsg(String instId, String stepId, String userId,
                                        String message, String operator) {
        log.info("单用户催办: instId={}, stepId={}, userId={}, operator={}",
                instId, stepId, userId, operator);

        return sendUrgeMsg(instId, stepId, List.of(userId), message, operator);
    }

    /**
     * 保存催办日志
     */
    private void saveUrgeLog(String instId, String stepId, List<String> userIds,
                             String message, String operator) {
        InstUrge urgeLog = new InstUrge();
        urgeLog.setInstId(instId);
        urgeLog.setStepId(stepId);
        urgeLog.setUserIds(String.join(",", userIds));
        urgeLog.setMessage(message);
        urgeLog.setOperator(operator);
        urgeLog.setCreateTime(LocalDateTime.now());
        urgeLog.setDelFlag(0);
        instUrgeRepository.insert(urgeLog);
    }

    // ==================== 抄送消息 ====================

    /**
     * 发送抄送消息
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param ccUserIds 抄送的用户ID列表
     * @param opinion  抄送意见
     * @param operator 操作人ID
     * @return 发送结果
     */
    public SendResult sendCCMsg(String instId, String stepId, List<String> ccUserIds,
                                String opinion, String operator) {
        log.info("发送抄送消息: instId={}, stepId={}, ccUserCount={}, operator={}",
                instId, stepId, ccUserIds != null ? ccUserIds.size() : 0, operator);

        if (ccUserIds == null || ccUserIds.isEmpty()) {
            return SendResult.fail("抄送用户列表为空");
        }

        // 获取流程实例信息
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            return SendResult.fail("流程实例不存在: " + instId);
        }

        // 去重处理
        List<String> uniqueUsers = ccUserIds.stream()
                .distinct()
                .collect(Collectors.toList());

        // 保存抄送记录
        saveCCLog(instId, stepId, uniqueUsers, opinion, operator, instInfo);

        // 异步发送消息
        msgAsyncService.sendCCMsgAsync(instId, stepId, uniqueUsers, opinion, instInfo);

        return SendResult.success("抄送消息发送成功", uniqueUsers.size());
    }

    /**
     * 保存抄送记录
     */
    private void saveCCLog(String instId, String stepId, List<String> ccUserIds,
                           String opinion, String operator, InstInfo instInfo) {
        // 原本在循环里逐条 selectByInstIdAndUserId 判重，抄送人一多就是 N 次查询；改为循环前一次取回本实例已有的抄送对象。
        // 循环里新增成功的 userId 回写集合，保证同一次调用内的重复抄送人仍然只落一条。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<String> targets = ccUserIds == null ? List.of() : ccUserIds;
        Set<String> existedUserIds = new HashSet<>(BatchQueryUtil.queryInBatches(
                targets, BatchQueryUtil.DEFAULT_BATCH_SIZE,
                part -> instCcRepository.findCcToUserIds(instId, part)));

        for (String userId : targets) {
            // 检查是否已抄送过
            if (existedUserIds.contains(userId)) {
                log.warn("用户已抄送过: instId={}, userId={}", instId, userId);
                continue;
            }

            InstCc ccLog = new InstCc();
            ccLog.setInstId(instId);
            ccLog.setStepId(stepId);
            ccLog.setCcUserId(userId);
            ccLog.setOperator(operator);
            ccLog.setOpinion(opinion);
            ccLog.setReadStatus(0);
            ccLog.setCreateTime(LocalDateTime.now());
            ccLog.setDelFlag(0);
            instCcRepository.insert(ccLog);
            // 为空 userId 不入集合：原逻辑的判断对 NULL 恒为「未抄送过」，此处保持一致。
            if (userId != null) {
                existedUserIds.add(userId);
            }
        }
    }

    // ==================== 退回消息 ====================

    /**
     * 发送退回消息
     *
     * @param instId      流程实例ID
     * @param fromUserId  退回操作人ID
     * @param opinion     退回意见
     * @return 发送结果
     */
    public SendResult sendBackMsg(String instId, String fromUserId, String opinion) {
        log.info("发送退回消息: instId={}, fromUserId={}, opinion={}",
                instId, fromUserId, opinion);

        // 获取流程实例信息
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            return SendResult.fail("流程实例不存在: " + instId);
        }

        // 退回消息发给发起人
        String targetUserId = instInfo.getStarter();
        if (targetUserId == null || targetUserId.isEmpty()) {
            return SendResult.fail("未找到流程发起人");
        }

        // 异步发送消息
        msgAsyncService.sendBackMsgAsync(instId, fromUserId, targetUserId, opinion, instInfo);

        return SendResult.success("退回消息发送成功", 1);
    }

    // ==================== 待办消息 ====================

    /**
     * 发送待办消息
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param userIds  待办的用户ID列表
     * @param title    消息标题
     * @return 发送结果
     */
    public SendResult sendTodoMsg(String instId, String stepId, List<String> userIds, String title) {
        log.info("发送待办消息: instId={}, stepId={}, userCount={}",
                instId, stepId, userIds != null ? userIds.size() : 0);

        if (userIds == null || userIds.isEmpty()) {
            return SendResult.fail("待办用户列表为空");
        }

        // 获取流程实例信息
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            return SendResult.fail("流程实例不存在: " + instId);
        }

        // 异步发送消息
        msgAsyncService.sendTodoMsgAsync(instId, stepId, userIds, title, instInfo);

        return SendResult.success("待办消息发送成功", userIds.size());
    }

    // ==================== 内部类/结果类 ====================

    /**
     * 消息发送结果
     */
    @lombok.Data
    @lombok.Builder
    public static class SendResult {
        private boolean success;
        private String message;
        private int count;

        public static SendResult success(String message, int count) {
            return SendResult.builder()
                    .success(true)
                    .message(message)
                    .count(count)
                    .build();
        }

        public static SendResult fail(String message) {
            return SendResult.builder()
                    .success(false)
                    .message(message)
                    .count(0)
                    .build();
        }
    }

    /**
     * 消息内容
     */
    @lombok.Data
    @lombok.Builder
    public static class MsgContent {
        /**
         * 接收用户ID
         */
        private String toUserId;

        /**
         * 消息标题
         */
        private String title;

        /**
         * 消息内容
         */
        private String content;

        /**
         * 业务ID
         */
        private String bizId;

        /**
         * 业务类型
         */
        private String bizType;

        /**
         * 步骤ID
         */
        private String stepId;

        /**
         * 扩展数据
         */
        private Map<String, String> extra;
    }

    /**
     * 消息发送器接口
     * 具体实现可以是 WebSocket、邮件、钉钉、企业微信等
     */
    public interface MsgSender {
        /**
         * 发送消息
         */
        void send(MsgContent msg);
    }

    /**
     * 默认日志消息发送器
     * <p>用于开发环境，将消息打印到日志而不是实际发送
     */
    @Service
    public static class DefaultMsgSender implements MsgSender {
        private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DefaultMsgSender.class);

        @Override
        public void send(MsgContent msg) {
            log.info("【消息发送】toUserId={}, title={}, content={}, bizId={}, bizType={}",
                    msg.getToUserId(), msg.getTitle(), msg.getContent(),
                    msg.getBizId(), msg.getBizType());
        }
    }
}
