package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.notify.NotifyChannel;
import org.flowengine.workflow.application.workflow.notify.NotifyEventType;
import org.flowengine.workflow.application.workflow.notify.NotifyLevel;
import org.flowengine.workflow.application.workflow.notify.NotifyStandard;
import org.flowengine.workflow.domain.model.subscription.WfSubscribeNotify;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 通知应用服务 - 提供流程通知功能
 *
 * <p><strong>20260804-重构</strong>：把所有业务通知方法（sendTodoNotification / sendCarbonCopyNotification /
 * sendTransferNotification / sendAddSignNotification / sendUrgeNotification / ...）统一收敛到本类，
 * 文案 + 等级 + 渠道（IN_APP / WEBSOCKET / IM）由 {@link NotifyStandard} 字典统一管理。
 * 任何流程业务方要发通知，<strong>只</strong>调用本类的公开 send 方法；不要再直接写 mapper。</p>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class NotificationApplicationService implements ApplicationContextAware {

    // 20260723-修复：notifyId 生成用递增序列替代 Random，避免同一毫秒内碰撞
    private static final AtomicLong NOTIFY_SEQ = new AtomicLong(0);
    // 20260723-修复：ObjectMapper 改为 static 复用，避免每次 new 开销
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NotificationApplicationService.class);

    private static final String READ = "READ";
    private static final String UNREAD = "UNREAD";
    private static final String SENT = "SENT";
    private static final String IN_APP = "IN_APP";

    private final WfSubscribeNotifyRepository notifyRepository;

    /**
     * Spring 容器上下文（用于可选依赖查找）。
     * <p>20260804-新增：原本 IM 推送没接，原因是 IM 模块和 workflow 模块解耦得很好。
     * 这里用 ApplicationContext 按 bean 类名反射获取：
     *   - 引入 IM 时，bean 存在，反射调 {@code pushMessageToQueue(userId, msgId, content)}。
     *   - 未引入 IM 时，反射失败 → 静默跳过，记 debug 日志，不阻断主流程。
     * 这避免了 workflow 模块对 IM 模块的硬依赖。</p>
     */
    private ApplicationContext applicationContext;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    public void subscribe(String instId, String userId, boolean subscribe) {
        log.info("订阅动作: instId={}, userId={}, subscribe={}", instId, userId, subscribe);
    }

    @Transactional(rollbackFor = Exception.class)
    public void sendNotification(String userId, String title, String content, String type) {
        WfSubscribeNotify po = new WfSubscribeNotify();
        po.setNotifyId(UUID.randomUUID().toString().replace("-", ""));
        po.setUserId(userId);
        po.setTitle(title);
        po.setContent(content);
        po.setEventType(type);
        po.setNotifyType(IN_APP);
        po.setSendStatus(SENT);
        po.setSendTime(LocalDateTime.now());
        po.setReadStatus(UNREAD);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag(0);
        notifyRepository.insert(po);
    }

    public void sendUrgeNotification(String userId, String instId, String taskId, String title, String message) {
        // 20260804-标准化：走 NotifyStandard.URGE 标准模板，自动走 IM
        // 入参 title/message 仍保留（兼容老调用方），但实际渲染用标准模板
        NotifyStandard std = NotifyStandard.of(NotifyEventType.URGE);
        String stdTitle = std.renderTitle(title != null ? title : "系统", message != null ? message : "请尽快处理");
        String stdContent = std.renderContent(message != null ? message : "请尽快处理", title != null ? title : "系统");
        persistAndPush(userId, instId,
                message != null ? message : "请尽快处理",  // processName 暂用 message 兜底
                "催办节点",
                NotifyEventType.URGE, std, stdTitle, stdContent);
    }

/**
     * 发送流程待办通知（流程启动后给当前节点的待办人发通知）。
     *
     * <p>三渠道统一一条记录：站内列表 / 消息中心 / WebSocket 实时弹窗。</p>
     *
     * @param userId      接收人 ID
     * @param instId      流程实例 ID
     * @param processName 流程名称（展示用）
     * @param stepName    当前节点名称（展示用）
     * @param title       通知标题（兼容用，20260804 后统一用 NotifyStandard 模板）
     * @param content     通知内容（兼容用）
     * @return notifyId（用于已读互通）
     */
    public String sendTodoNotification(String userId, String instId, String processName, String stepName,
                                       String title, String content) {
        // 20260804-标准化：优先用 NotifyStandard 模板生成标准文案
        NotifyStandard std = NotifyStandard.of(NotifyEventType.WORKFLOW_TODO);
        String stdTitle = std.renderTitle(processName);
        String stdContent = std.renderContent(stepName);
        return persistAndPush(userId, instId, processName, stepName, NotifyEventType.WORKFLOW_TODO, std, stdTitle, stdContent);
    }

    /**
     * 发送流程抄送通知。
     *
     * <p>20260804-文案标准化：把标题固定为：
     *   "有一条消息【流程名称】抄送给你。请查收"</p>
     */
    public String sendCarbonCopyNotification(String userId, String instId, String processName,
                                            String stepName, String opinion) {
        NotifyStandard std = NotifyStandard.of(NotifyEventType.CARBON_COPY);
        String title = std.renderTitle(processName);
        String opinionSuffix = (opinion != null && !opinion.isBlank()) ? ",抄送意见:" + opinion : "";
        String content = std.renderContent(stepName, opinionSuffix);
        return persistAndPush(userId, instId, processName, stepName, NotifyEventType.CARBON_COPY, std, title, content);
    }

    /**
     * 发送流程转交通知。
     *
     * <p>20260804-标准化：文案模板收敛到 NotifyStandard.TRANSFER，自动额外走 IM 推送。</p>
     */
    public String sendTransferNotification(String userId, String instId, String processName,
                                           String stepName, String fromUserId) {
        NotifyStandard std = NotifyStandard.of(NotifyEventType.TRANSFER);
        String title = std.renderTitle(processName);
        String content = std.renderContent(fromUserId, stepName);
        return persistAndPush(userId, instId, processName, stepName, NotifyEventType.TRANSFER, std, title, content);
    }

    /**
     * 发送加签通知。
     *
     * <p>20260804-标准化：文案模板收敛到 NotifyStandard.ADD_SIGN，自动额外走 IM 推送。</p>
     */
    public String sendAddSignNotification(String userId, String instId, String processName,
                                          String stepName, String fromUserId) {
        NotifyStandard std = NotifyStandard.of(NotifyEventType.ADD_SIGN);
        String title = std.renderTitle(processName);
        String content = std.renderContent(fromUserId, stepName);
        return persistAndPush(userId, instId, processName, stepName, NotifyEventType.ADD_SIGN, std, title, content);
    }

    /**
     * 给下一节点的所有新待办人发"待办通知"。
     *
     * <p>调用方：{@code SubmitPostProcessService.initNextStepSignUser()} 写完新 step_sign_user 后立刻调。</p>
     *
     * @param nextStepAssignees 新节点的全部用户（主办人 ∪ 经办人，已去重）
     */
    public void sendNextStepTodoBatch(String instId, String processName, String nextStepName, java.util.Collection<String> nextStepAssignees) {
        if (nextStepAssignees == null || nextStepAssignees.isEmpty()) {
            return;
        }
        for (String userId : nextStepAssignees) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            try {
                String title = "您有一条【" + processName + "】业务需要办理";
                String content = "当前节点:" + nextStepName + ",请尽快处理";
                sendTodoNotification(userId, instId, processName, nextStepName, title, content);
                log.info("[代办人变化] 已发下一节点待办通知: instId={}, userId={}, stepName={}", instId, userId, nextStepName);
            } catch (Exception ex) {
                log.error("[代办人变化] 发下一节点待办通知失败: instId={}, userId={}, err={}",
                        instId, userId, ex.getMessage(), ex);
            }
        }
    }

    /**
     * 通用：写一条 fe_wf_subscribe_notify + WebSocket 实时推送 + （可选）IM 推送。
     * <p>20260804-重构：所有 sendXxx 通知方法都最终走这里。
     *   - 渠道：{@link NotifyStandard#getChannels()} 决定（IN_APP / WEBSOCKET 必走；IM 按配置走）
     *   - 等级：payload 里增加 level 字段，前端按此映射 naive-ui 弹窗颜色
     *   - IM：只在 NotifyStandard.routes 包含 IM 且 imMessageQueueServiceProvider 有 bean 时触发</p>
     */
    private String persistAndPush(String userId, String instId, String processName, String stepName,
                                  NotifyEventType eventType, NotifyStandard std,
                                  String title, String content) {
        String eventTypeCode = eventType != null ? eventType.getCode() : "UNKNOWN";
        String eventName = std != null ? std.getEventType().getDisplayName() : eventTypeCode;
        NotifyLevel level = std != null ? std.getLevel() : NotifyLevel.INFO;
        boolean enableIm = std != null && std.hasChannel(NotifyChannel.IM);
        // 1) 写站内通知
        String notifyId;
        try {
            WfSubscribeNotify po = new WfSubscribeNotify();
            String numericId = String.valueOf(System.currentTimeMillis())
                    + String.format("%06d", NOTIFY_SEQ.incrementAndGet());
            po.setNotifyId(numericId);
            po.setInstId(instId);
            po.setEventType(eventTypeCode);
            po.setUserId(userId);
            po.setTitle(title);
            po.setContent(content);
            po.setNotifyType(IN_APP);
            po.setSendStatus(SENT);
            po.setSendTime(LocalDateTime.now());
            po.setReadStatus(UNREAD);
            po.setCreateTime(LocalDateTime.now());
            po.setDelFlag(0);
            notifyRepository.insert(po);
            notifyId = po.getNotifyId();
            log.info("[通知] 已写入: userId={}, instId={}, notifyId={}, eventType={}, level={}",
                    userId, instId, notifyId, eventTypeCode, level.getCode());
        } catch (Exception ex) {
            log.error("[通知] 写入失败: userId={}, instId={}, eventType={}, err={}",
                    userId, instId, eventTypeCode, ex.getMessage(), ex);
            return null;
        }
        // 1.5) 20261121-chenweihua：待办/抄送补投「内部消息中心(fe_oa_notice) + IM 助手好友消息」。
        // 原因：顶栏铃铛列表与 /notification/notification 通知页只读 fe_oa_notice，IM 会话只读 im_message；
        // 仅 1)2) 的 fe_wf_subscribe_notify + WS 推送刷新即丢，三处接收点收不到持久化消息。
        // 必须放在 2) WS 推送之前：桥为独立事务立即提交，保证前端收到 WS 后任何一次
        // loadNotices（用 DB 行整体替换内存 WS 条目）都能查到该行，避免窄窗口内下拉短暂丢消息。
        // 反射调桥避免 workflow 模块硬依赖 IM/notice 模块（与 pushToIm 同一可选依赖模式）。
        if (eventType == NotifyEventType.WORKFLOW_TODO || eventType == NotifyEventType.CARBON_COPY) {
            pushToNoticeCenter(userId, instId, eventType, title);
        }
        // 2) WebSocket 实时推送
        try {
            Long sessionKey = parseLongSafely(userId);
            if (sessionKey == null) {
                log.debug("[通知] WebSocket 跳过（userId 非数字）: userId={}", userId);
            } else {
                java.util.Map<String, Object> payload = new java.util.HashMap<>();
                // 20260804-改造：payload.type 跟随 eventType（之前全部硬编码成 workflow_todo，
                // 导致抄送/加签/转交事件发到前端后被当作"待办"弹窗，文案也对不上）
                // 兼容：WORKFLOW_TODO 仍映射为前端旧的 "workflow_todo"，避免破坏现有前端分支。
                String wsType = eventTypeCode;
                if ("WORKFLOW_TODO".equals(eventTypeCode)) {
                    wsType = "workflow_todo";
                }
                payload.put("type", wsType);
                payload.put("notifyId", notifyId);
                payload.put("instId", instId);
                payload.put("title", title);
                payload.put("content", content);
                payload.put("processName", processName);
                payload.put("stepName", stepName);
                payload.put("eventType", eventTypeCode);
                payload.put("eventName", eventName);
                payload.put("level", level.getCode()); // 新增：前端按此映射弹窗颜色
                // 20261121-chenweihua：修复跳转路由——/workflow/workflow/mine/detail 在前端不存在（点击 404）。
                // 真实路由为 /workflow/form-detail/:instanceId/:definitionId(.*)，definitionId 可空但必须保留尾斜杠；
                // detail.vue 按后端 funList 自动区分"办理流程/查看详情"（已办过的人点进去就是查看）。
                payload.put("targetUrl", "/workflow/form-detail/" + instId + "/");
                payload.put("time", java.time.LocalDateTime.now().toString());
                String json = JSON.writeValueAsString(payload);
                org.flowengine.common.websocket.utils.WebSocketUtils.sendMessage(sessionKey, json);
                log.debug("[通知] WebSocket 推送成功: userId={}, notifyId={}, level={}", userId, notifyId, level.getCode());
            }
        } catch (Throwable ex) {
            log.warn("[通知] WebSocket 推送失败（不阻断主流程）: userId={}, err={}", userId, ex.getMessage());
        }
        // 3) IM 推送（可选）
        if (enableIm) {
            try {
                pushToIm(userId, notifyId, instId, processName, stepName, eventTypeCode, eventName, level, title, content);
            } catch (Throwable ex) {
                log.warn("[通知] IM 推送失败（不阻断主流程）: userId={}, err={}", userId, ex.getMessage());
            }
        }
        return notifyId;
    }

    /**
     * 通过 IM 推送通知。
     * <p>20260804-新增：走 {@code ImMessageQueueService.pushMessageToQueue(userId, msgId, content)}，
     * 该方法依赖 Redis Stream + IM WebSocket 实现实时推送 + 离线消息存储（7 天 TTL）。</p>
     *
     * <p><strong>可选依赖</strong>：用 ApplicationContext 按类名查找（避免硬依赖）：
     *   - 模块未引入 IM：bean 不存在 → 静默跳过，记 debug 日志。
     *   - 模块引入 IM：反射调 pushMessageToQueue(userId, msgId, content)。</p>
     */
    private void pushToIm(String userId, String notifyId, String instId, String processName,
                          String stepName, String eventTypeCode, String eventName,
                          NotifyLevel level, String title, String content) {
        if (applicationContext == null) {
            log.debug("[通知] IM 跳过（applicationContext 未注入，单元测试场景）: userId={}", userId);
            return;
        }
        Object imQueueService = null;
        try {
            // 通过类名查找，避免硬依赖 import（IM 模块不存在时 Class.forName 也能 fail-fast）
            Class<?> imQueueClass = Class.forName("org.flowengine.application.im.service.ImMessageQueueService");
            imQueueService = applicationContext.getBean(imQueueClass);
        } catch (ClassNotFoundException cnfe) {
            log.debug("[通知] IM 跳过（flowengine-im-application 未引入）: userId={}", userId);
            return;
        } catch (Exception ex) {
            log.debug("[通知] IM 跳过（ImMessageQueueService bean 未注册）: userId={}, err={}", userId, ex.getMessage());
            return;
        }
        try {
            // 构造 IM 消息内容：JSON 格式，包含通知全部字段 + targetUrl，方便 IM 端点击跳转
            // 20260804-修复：原本用 Map.of(...) 但其上限是 10 对 K-V，这里 13 对超过上限编译报错。
            // 改用 LinkedHashMap.put(...)。
            LinkedHashMap<String, Object> imPayload = new LinkedHashMap<>(16);
            imPayload.put("type", "workflow_notify");
            imPayload.put("notifyId", notifyId);
            imPayload.put("instId", instId);
            imPayload.put("title", title);
            imPayload.put("content", content);
            imPayload.put("processName", processName == null ? "" : processName);
            imPayload.put("stepName", stepName == null ? "" : stepName);
            imPayload.put("eventType", eventTypeCode);
            imPayload.put("eventName", eventName);
            imPayload.put("level", level.getCode());
            // 20261121-chenweihua：同上，改为真实存在的流程详情路由（保留尾斜杠）
            imPayload.put("targetUrl", "/workflow/form-detail/" + instId + "/");
            imPayload.put("time", java.time.LocalDateTime.now().toString());
            String imContent = JSON.writeValueAsString(imPayload);
            // 反射调用 pushMessageToQueue(String userId, String msgId, String content)
            java.lang.reflect.Method m = imQueueService.getClass()
                    .getMethod("pushMessageToQueue", String.class, String.class, String.class);
            Object recordId = m.invoke(imQueueService, userId, notifyId, imContent);
            log.info("[通知] IM 推送成功: userId={}, notifyId={}, recordId={}", userId, notifyId, recordId);
        } catch (NoSuchMethodException nsme) {
            log.warn("[通知] IM 推送失败：ImMessageQueueService.pushMessageToQueue 方法签名不匹配: {}", nsme.getMessage());
        } catch (Throwable t) {
            log.warn("[通知] IM 推送失败: userId={}, err={}", userId, t.getMessage());
        }
    }

    /**
     * 20261121-chenweihua：把待办/抄送通知补投到「内部消息中心 + IM 助手好友消息」两个持久化通道。
     *
     * <p>桥接服务 {@code ImWorkflowNoticeBridgeService} 放在 im-application 模块
     * （该模块同时依赖 notice-application 与 workflow-infrastructure，无循环依赖），
     * 这里按类名反射调用，签名全 String，避免 workflow 模块产生硬依赖：
     * {@code sendWorkflowNotice(toUserId, content, contentUrl, functionCode)}。</p>
     *
     * <p>functionCode 对应 fe_oa_notice_module 的功能编码：201=待办、204=抄送，
     * 通知页据此 join 出「待办/抄送」标签。content 直接用标准标题文案（即需求要求的整句消息）。</p>
     *
     * <p>失败只记 warn 不阻断：桥内部自带独立事务与逐渠道 try/catch，
     * 未引入 IM 模块时 Class.forName 失败 → 静默跳过。</p>
     */
    private void pushToNoticeCenter(String userId, String instId, NotifyEventType eventType, String title) {
        if (applicationContext == null) {
            log.debug("[通知] 内部消息/IM助手跳过（applicationContext 未注入）: userId={}", userId);
            return;
        }
        try {
            Class<?> bridgeClass = Class.forName("org.flowengine.application.im.service.ImWorkflowNoticeBridgeService");
            Object bridge = applicationContext.getBean(bridgeClass);
            // 待办=201、抄送=204（fe_oa_notice_module 功能编码，决定通知页标签）
            String functionCode = eventType == NotifyEventType.WORKFLOW_TODO ? "201" : "204";
            java.lang.reflect.Method m = bridgeClass.getMethod("sendWorkflowNotice",
                    String.class, String.class, String.class, String.class);
            // 20261121-chenweihua：contentUrl 改为真实流程详情路由（保留尾斜杠），通知中心点消息才能跳转
            m.invoke(bridge, userId, title, "/workflow/form-detail/" + instId + "/", functionCode);
        } catch (ClassNotFoundException cnfe) {
            log.debug("[通知] 内部消息/IM助手跳过（flowengine-im-application 未引入）: userId={}", userId);
        } catch (Throwable t) {
            log.warn("[通知] 内部消息/IM助手投递失败（不阻断主流程）: userId={}, err={}", userId, t.getMessage());
        }
    }

    private static Long parseLongSafely(String s) {
        if (s == null) return null;
        try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return null; }
    }

    /**
     * 20261121-chenweihua：D8 —— 流程状态变更通知（当前唯一调用方：办结时通知发起人）。
     * 原实现无调用方且文案只有 "old -> new"，看不出是哪条流程；
     * 增加 processName 入参把流程标题带进文案（无其他调用方，改签名零影响）。
     */
    public void sendStatusChangeNotification(String userId, String instId, String processName, String oldStatus, String newStatus) {
        String name = (processName == null || processName.isBlank()) ? "" : "「" + processName + "」";
        sendWorkflowNotification(userId, instId, "STATUS_CHANGE", "状态变更", "流程状态变更",
                "流程" + name + "状态变更：" + oldStatus + " → " + newStatus);
    }

    public void sendSubscriptionNotification(String userId, String instId, String eventType, String content) {
        sendWorkflowNotification(userId, instId, eventType, eventType, "流程订阅通知", content);
    }

    public long getUnreadCount(String userId) {
        if (userId == null || userId.isBlank()) {
            return 0;
        }
        return notifyRepository.countUnreadByUserId(userId);
    }

    /**
     * 门户消息列表（带分页 + 简单过滤）。
     * 供 /fe/message/list、/notification/list 共同使用，三渠道统一一条数据。
     */
    public NotificationPage getMessageListForPortal(String userId, String readStatus, int page, int size) {
        List<Map<String, Object>> list = getNotificationList(userId, page, size, readStatus);
        long total = countByUserAndStatus(userId, readStatus);
        return new NotificationPage(list, total, page, size);
    }

    private long countByUserAndStatus(String userId, String readStatus) {
        if (userId == null || userId.isBlank()) return 0L;
        return notifyRepository.countByUserIdAndStatus(userId, readStatus);
    }

    /**
     * 简单分页结果包装
     */
    public static class NotificationPage {
        private final List<Map<String, Object>> list;
        private final long total;
        private final int page;
        private final int size;

        public NotificationPage(List<Map<String, Object>> list, long total, int page, int size) {
            this.list = list;
            this.total = total;
            this.page = page;
            this.size = size;
        }
        public List<Map<String, Object>> getList() { return list; }
        public long getTotal() { return total; }
        public int getPage() { return page; }
        public int getSize() { return size; }
    }

    public List<Map<String, Object>> getNotificationList(String userId, int page, int size) {
        return getNotificationList(userId, page, size, null);
    }

    public List<Map<String, Object>> getNotificationList(String userId, int page, int size, String readStatus) {
        int pageNo = page < 1 ? 1 : page;
        int pageSize = size < 1 ? 20 : size;
        return notifyRepository.findPageByUserId(userId, readStatus, pageNo, pageSize)
                .stream()
                .map(this::toMap)
                .toList();
    }

    /**
     * 20261017-R2B(R2-047)：标记已读带归属校验，仅本人通知可标记，防枚举 ID 改他人通知状态。
     * <p>
     * 20261019-安全加固（SEC-02-03）：仓储签名补 userId，SQL 的 WHERE 带上 user_id 归属条件，
     * 与 existsByNotifyIdAndUserId 预检形成双保险；原不带 userId 的重载（越权口子、且已无调用方）
     * 随本次一并删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(String notificationId, String userId) {
        if (notificationId == null || notificationId.isBlank() || userId == null || userId.isBlank()) {
            return;
        }
        if (!notifyRepository.existsByNotifyIdAndUserId(notificationId, userId)) {
            return;
        }
        notifyRepository.markAsRead(notificationId, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void markAllAsRead(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        notifyRepository.markAllAsReadByUserId(userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteNotification(String notificationId) {
        if (notificationId == null || notificationId.isBlank()) {
            return;
        }
        notifyRepository.deleteById(notificationId);
    }

    /**
     * 20261017-R2B(R2-047)：删除通知带归属校验，仅本人通知可删，防枚举 ID 删他人通知。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteNotification(String notificationId, String userId) {
        if (notificationId == null || notificationId.isBlank() || userId == null || userId.isBlank()) {
            return;
        }
        if (!notifyRepository.existsByNotifyIdAndUserId(notificationId, userId)) {
            return;
        }
        notifyRepository.deleteById(notificationId);
    }

    public List<Map<String, Object>> getNotificationListByType(String userId, String eventType, String readStatus, int page, int size) {
        int pageNo = page < 1 ? 1 : page;
        int pageSize = size < 1 ? 20 : size;
        return notifyRepository.findPageByUserIdAndEventType(userId, eventType, readStatus, pageNo, pageSize)
                .stream()
                .map(this::toMap)
                .toList();
    }

    /**
     * 旧版 sendWorkflowNotification 的兼容入口：直接调 {@link #persistAndPush} 走标准推送。
     * <p>20260804-重构：原本只写站内表（无 WS、无 IM），现在升级走统一推送，
     * 避免"老调用方"的通知只落库不弹窗。</p>
     */
    private void sendWorkflowNotification(String userId, String instId, String eventTypeCode, String eventName, String title, String content) {
        NotifyEventType eventType = NotifyEventType.of(eventTypeCode);
        NotifyStandard std = NotifyStandard.of(eventType);
        // 兜底：未知事件类型用 INFO 等级 + 仅走 IN_APP/WEBSOCKET
        if (std == null) {
            std = NotifyStandard.of(NotifyEventType.SUBSCRIPTION); // 默认模板
        }
        persistAndPush(userId, instId, "", "", eventType, std, title, content);
    }

    private Map<String, Object> toMap(WfSubscribeNotify po) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", po.getNotifyId());
        item.put("notifyId", po.getNotifyId());
        item.put("instId", po.getInstId());
        item.put("eventType", po.getEventType());
        // 20260804-新增：前端 CarbonCopyTab/FlowTodoTab/SystemMessageTab 显示用的"事件类型名"+"事件等级"
        // 同时映射出 message-list 期望的 functionName 字段（兼容现有前端）
        NotifyEventType eventType = NotifyEventType.of(po.getEventType());
        String displayEventName = eventType != null ? eventType.getDisplayName() : "通知";
        NotifyLevel level = NotifyStandard.of(eventType) != null
                ? NotifyStandard.of(eventType).getLevel()
                : NotifyLevel.INFO;
        item.put("eventName", displayEventName);
        item.put("level", level.getCode());
        // 兼容旧字段：functionName（前端用这个字段渲染彩色 tag，"催办"→红色、"加签/转交"→橙色 等）
        item.put("functionName", displayEventName);
        item.put("title", po.getTitle());
        item.put("content", po.getContent());
        item.put("notifyType", po.getNotifyType());
        item.put("readStatus", po.getReadStatus());
        item.put("read", READ.equals(po.getReadStatus()));
        item.put("sendTime", po.getSendTime());
        item.put("createTime", po.getCreateTime());
        // 20261121-chenweihua：站内列表 targetUrl 同步改为真实流程详情路由（保留尾斜杠）
        item.put("targetUrl", po.getInstId() == null ? null : "/workflow/form-detail/" + po.getInstId() + "/");
        return item;
    }
}
