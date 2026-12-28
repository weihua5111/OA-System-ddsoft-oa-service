package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.MessageSearchPageDTO;
import org.flowengine.application.im.dto.MessageMentionPageDTO;
import org.flowengine.application.im.service.ImMessageMentionService;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImGroupFileService;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImMessageAuditLogService;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.application.im.service.ImPushService;
import org.flowengine.application.im.service.ImReadRecordService;
import org.flowengine.application.im.service.ImSensitiveWordService;
import org.flowengine.application.im.service.ImMessageWithdrawService;
import org.flowengine.application.im.dto.MessageWithdrawDTO;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.application.im.service.ImChatSessionWriter;
import org.flowengine.application.im.service.ImMessageOutboxDispatcher;
import org.flowengine.application.im.port.ImAppfaPushPort;
import org.flowengine.application.im.service.ImConversationReadCursorService;
import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.model.value.ChatType;
import org.flowengine.im.domain.repository.GroupRepository;
import org.flowengine.im.domain.repository.ImChatSessionRepository;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.im.domain.repository.ImMessageOutboxPort;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.repository.ImUserBlacklistRepository;
import org.flowengine.im.domain.repository.ImMessageCachePort;
import org.flowengine.im.domain.repository.ImMessageSearchHistoryStorePort;
import org.flowengine.im.domain.model.row.ImMessageSearchHistory;
import org.flowengine.im.domain.model.row.ImMessageMention;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.im.domain.repository.ImMessageMonitorPort;
import org.flowengine.im.domain.repository.ImGroupMemberCachePort;
import org.flowengine.im.domain.repository.ImIdempotencyPort;
import org.flowengine.im.domain.repository.ImRealtimePushPort;
// IM 助手会话已读 → 镜像读掉 OA 流程通知（通知中心角标同口径）
import org.flowengine.notice.domain.repository.sys.SysNoticeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.alibaba.fastjson2.JSONObject;

import java.time.LocalDateTime;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

/**
 * IM消息应用服务实现 - 高性能版
 * <p>
 * 优化点：
 * 1. 消息先落库（保证持久化）
 * 2. 异步推送到 Redis Stream
 * 3. 异步触发 WebSocket 推送
 * 4. 使用 Spring @Async 异步化非关键路径
 * 5. 事务优化：@Transactional 只包裹核心落库逻辑
 * 6. 完整的性能监控和异常告警
 *
 */
@Slf4j
@Service
public class ImMessageApplicationServiceImpl implements ImMessageApplicationService {

    /**
     * 单次已读详情查询的消息条数上限。ids 来自前端的逗号分隔串，
     * 不设限时会先拼出同规模的 SQL IN，再把每条消息的已读人展开成同规模的 Redis 查询。
     */
    private static final int MAX_READ_INFO_BATCH = 200;

    /** 幂等键长度上限，与 im_message.client_msg_id 的 varchar(64) 对齐。 */
    private static final int CLIENT_MSG_ID_MAX_LENGTH = 64;

    /**
     * 单次历史消息条数上限。limit 来自请求参数，不设限等于允许构造参数
     * 把一次游标翻页变成全量拉取；前端实际只用到 20~100。
     */
    private static final int MAX_HISTORY_LIMIT = 100;

    private final ImMessageRepository messageRepository;
    private final ImMessageCachePort messageCacheService;
    private final ImMessageMonitorPort monitorService;
    private final ImSecurityPort securityUtil;
    /** 会话写入器（原生发送与 appfa 跨端桥接共用同一份 im_session 维护逻辑） */
    private final ImChatSessionWriter chatSessionWriter;
    private final ImMessageEndpointService messageEndpointService;
    private final ImMessageStateService messageStateService;
    private final ImPushService pushService;
    /**
     * 统一三通道推送门面（WebSocket + SSE + Polling）。
     * 之前本类只能走 {@link ImPushService} 的 SSE 通道，前端一旦跑在 WebSocket 策略上，
     * HTTP 路径产生的消息与回执就全都收不到。
     */
    private final ImRealtimePushPort realtimePushService;
    /** 已读记录（谁在什么时候读了哪条消息） */
    private final ImReadRecordService readRecordService;
    private final ImGroupApplicationService groupApplicationService;

    /**
     * 群消息发送热路径只查当前发送人这一行成员记录。
     * 原实现调用 getGroupMembers() 全量拉取群成员并批量查 sys_user，群越大每条消息越慢。
     */
    private final ImGroupMemberRepository groupMemberRepository;

    /**
     * 群全员禁言校验需要读取群的全员禁言开关（仅开启时才产生这次主键查询）。
     */
    private final GroupRepository groupRepository;
    /** 移动端 appfa 实时推送端口（两端共用原生表，只需额外推 SSE，不做写库桥接） */
    private final ObjectProvider<ImAppfaPushPort> appfaPushPortProvider;
    /** 敏感词过滤服务 */
    private final ImSensitiveWordService sensitiveWordService;
    /** 消息审计日志服务 */
    private final ImMessageAuditLogService auditLogService;
    /** P1-8新增：群成员缓存服务 */
    private final ImGroupMemberCachePort groupMemberCacheService;
    /** P1-10新增：幂等性服务 */
    private final ImIdempotencyPort idempotencyService;
    /** Sprint C新增：会话读游标服务 */
    private final ImConversationReadCursorService conversationReadCursorService;
    /** 统一撤回（时效 + 推送） */
    private final ImMessageWithdrawService withdrawService;
    /** P1-5：搜索历史 */
    private final ImMessageSearchHistoryStorePort searchHistoryMapper;
    /** @提及（权限校验、明细落库、未读清零） */
    private final ImMessageMentionService mentionService;
    /**
     * 会话仓储 —— 清空聊天记录后要按库里口径把 im_session.unread_count 归零，
     * 否则会话列表读的是存储列、消息表已经没有未读行了，刷新后红点还在（界面 ≠ 数据）。
     */
    private final ImChatSessionRepository chatSessionRepository;

    /**
     * 群聊附件归档到群文件夹。
     * 发送图片/视频/文件时，把同一份附件登记到建群时绑定的文件管理目录，形成「群文件」。
     */
    private final ImGroupFileService groupFileService;

    /**
     * OA 站内信仓储 —— 助手会话被阅读后，把该发送人发给读者的
     * 流程通知（待办 201 / 抄送 204）镜像标已读，避免通知中心角标与助手会话未读对不齐。
     */
    private final SysNoticeRepository sysNoticeRepository;

    /**
     * 黑名单仓储 —— 单聊发送前判定「接收人是否拉黑了发送人」，命中则拒收。
     * 只用于单聊；群聊不做拦截（同群成员仍可正常发言）。
     */
    private final ImUserBlacklistRepository blacklistRepository;

    /** 事务 Outbox 端口：审计/推送/群未读事件与消息 INSERT 同事务落库 */
    private final ImMessageOutboxPort outboxPort;
    /** Outbox 派发器（@Lazy 断开与推送链路的潜在构造环） */
    private final ImMessageOutboxDispatcher outboxDispatcher;

    @Autowired
    public ImMessageApplicationServiceImpl(
            ImMessageRepository messageRepository,
            ImMessageCachePort messageCacheService,
            ImMessageMonitorPort monitorService,
            ImSecurityPort securityUtil,
            ImChatSessionWriter chatSessionWriter,
            ImMessageEndpointService messageEndpointService,
            ImMessageStateService messageStateService,
            ImPushService pushService,
            ImRealtimePushPort realtimePushService,
            ImReadRecordService readRecordService,
            @Lazy ImGroupApplicationService groupApplicationService,
            ObjectProvider<ImAppfaPushPort> appfaPushPortProvider,
            ImSensitiveWordService sensitiveWordService,
            ImMessageAuditLogService auditLogService,
            ImGroupMemberCachePort groupMemberCacheService,
            ImIdempotencyPort idempotencyService,
            ImConversationReadCursorService conversationReadCursorService,
            ImMessageWithdrawService withdrawService,
            ImMessageSearchHistoryStorePort searchHistoryMapper,
            ImMessageMentionService mentionService,
            ImChatSessionRepository chatSessionRepository,
            ImGroupFileService groupFileService,
            ImGroupMemberRepository groupMemberRepository,
            GroupRepository groupRepository,
            SysNoticeRepository sysNoticeRepository,
            ImUserBlacklistRepository blacklistRepository,
            ImMessageOutboxPort outboxPort,
            @Lazy ImMessageOutboxDispatcher outboxDispatcher) {
        this.messageRepository = messageRepository;
        this.messageCacheService = messageCacheService;
        this.monitorService = monitorService;
        this.securityUtil = securityUtil;
        this.chatSessionWriter = chatSessionWriter;
        this.messageEndpointService = messageEndpointService;
        this.messageStateService = messageStateService;
        this.pushService = pushService;
        this.realtimePushService = realtimePushService;
        this.readRecordService = readRecordService;
        this.groupApplicationService = groupApplicationService;
        this.appfaPushPortProvider = appfaPushPortProvider;
        this.sensitiveWordService = sensitiveWordService;
        this.auditLogService = auditLogService;
        this.groupMemberCacheService = groupMemberCacheService;
        this.idempotencyService = idempotencyService;
        this.conversationReadCursorService = conversationReadCursorService;
        this.withdrawService = withdrawService;
        this.searchHistoryMapper = searchHistoryMapper;
        this.mentionService = mentionService;
        this.chatSessionRepository = chatSessionRepository;
        this.groupFileService = groupFileService;
        this.groupMemberRepository = groupMemberRepository;
        this.groupRepository = groupRepository;
        this.sysNoticeRepository = sysNoticeRepository;
        this.blacklistRepository = blacklistRepository;
        this.outboxPort = outboxPort;
        this.outboxDispatcher = outboxDispatcher;
    }

    /**
     * 发送消息 - 高性能异步版本
     * <p>
     * 流程：
     * 1. 幂等性检查
     * 2. 构建消息实体
     * 3. 事务内落库（核心持久化）
     * 4. 事务提交后异步推送
     *
     * @param command 发送消息命令
     * @return 消息DTO
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageDTO sendMessage(SendMessageCommand command) {
        long startTime = System.currentTimeMillis();
        String userIdStr = null;
        String msgId = null;
        String toUserId = null;
        String clientMsgId = null;
        boolean success = false;
        boolean idempotencyAcquired = false;

        try {
            // ========== 1. 幂等性检查 ==========
            clientMsgId = firstNonBlank(command.clientMsgId(), command.msgId(), command.cid());
            if (clientMsgId != null && clientMsgId.length() > CLIENT_MSG_ID_MAX_LENGTH) {
                // im_message.client_msg_id 为 varchar(64)：提前按业务参数校验拒绝，
                // 避免落库时才抛 DataIntegrityViolationException 被当成未知服务端异常
                throw new IllegalArgumentException(
                        "客户端消息ID长度不能超过 " + CLIENT_MSG_ID_MAX_LENGTH + " 个字符");
            }
            if (clientMsgId != null && !clientMsgId.isBlank()) {
                // P1-10优化：Redis SETNX分布式防重
                if (!idempotencyService.tryAcquire(clientMsgId)) {
                    // G1-2 修复：并发重发时对手请求可能已持锁但事务未提交，
                    // 立即查库会误判为「重复请求」而硬拒绝。短自旋等待对手事务提交后重查。
                    Optional<ImMessage> existingMessage = spinFindByClientMsgId(clientMsgId);
                    if (existingMessage.isPresent()) {
                        log.info("[Message] 幂等性检查拒绝重复请求(自旋后命中): clientMsgId={}", clientMsgId);
                        MessageDTO existingDto = toMessageDTO(existingMessage.get(), String.valueOf(getCurrentUserId()));
                        String idempotentChatType = normalizeChatType(command.type());
                        doAsyncPushAfterCommit(
                                existingDto,
                                command.toUserId(),
                                String.valueOf(getCurrentUserId()),
                                startTime,
                                idempotentChatType);
                        return existingDto;
                    }
                    throw new IllegalStateException("重复的消息请求");
                }
                idempotencyAcquired = true;

                Optional<ImMessage> existingMessage = messageRepository.findByClientMsgId(clientMsgId);
                if (existingMessage.isPresent()) {
                    log.info("[Message] 消息已存在，幂等返回并补推: clientMsgId={}, msgId={}",
                            clientMsgId, existingMessage.get().getMsgId());
                    // 已有消息：释放本次 SETNX，避免占用 5min 窗口
                    idempotencyService.release(clientMsgId);
                    idempotencyAcquired = false;
                    MessageDTO existingDto = toMessageDTO(existingMessage.get(), String.valueOf(getCurrentUserId()));
                    String idempotentChatType = normalizeChatType(command.type());
                    doAsyncPushAfterCommit(
                            existingDto,
                            command.toUserId(),
                            String.valueOf(getCurrentUserId()),
                            startTime,
                            idempotentChatType);
                    return existingDto;
                }
            }

            // ========== 2. 用户校验 ==========
            Long userId = getCurrentUserId();
            if (userId == null) {
                throw new RuntimeException("用户未登录");
            }
            userIdStr = String.valueOf(userId);
            toUserId = command.toUserId();

            // P1-11优化：发送前校验群成员和禁言状态
            String chatType = normalizeChatType(command.type());
            if ("group".equals(chatType)) {
                validateGroupMessagePermission(userIdStr, toUserId);
            }

            // 单聊拒收：接收人已把我拉黑时，消息不落库也不推送，直接告知发送方。
            // 走唯一索引 (user_id, blocked_user_id) 的点查，不额外建表扫描。
            if ("friend".equals(chatType) && toUserId != null && !toUserId.isBlank()
                    && blacklistRepository.exists(toUserId, userIdStr)) {
                throw new IllegalArgumentException("对方拒收了你的消息");
            }

            // ========== 3. 构建会话ID ==========
            String sessionId = buildChatSessionId(userIdStr, toUserId, command.type());
            String fromUsername = getCurrentUserName(userId);

            // ========== 4. 构建消息实体 ==========
            ImMessage message = new ImMessage();
            // P1-10修复：id使用UUID生成，clientMsgId存储在单独字段
            message.setId(UUID.randomUUID().toString());
            message.setClientMsgId(clientMsgId != null && !clientMsgId.isBlank() ? clientMsgId : null);
            message.setSessionId(sessionId);
            message.setFromUserId(userIdStr);
            message.setFromUsername(fromUsername);
            message.setToUserId(toUserId);

            // 敏感词过滤
            // P1-2：语音等媒体消息 content 权威存相对路径 URL；时长走 duration/ext_data，避免把秒数当 content
            String originalContent = resolvePersistedContent(command);
            String filteredContent = sensitiveWordService.filterSensitiveWord(originalContent);
            message.setContent(filteredContent);

            message.setContentType(parseContentType(command.contentType()));
            message.setType(command.type());
            message.setQuoteId(resolveReplyMsgId(command));
            message.setQuoteContent(resolveReplyContent(command));
            message.setFileName(command.fileName());
            message.setFileUrl(command.fileUrl());
            message.setFileSize(command.fileSize());
            message.setDuration(resolveCommandDuration(command));
            message.setExtendData(mergeExtData(command));
            message.setCreateBy(userIdStr);
            message.setCreateTime(LocalDateTime.now());

            // ========== 4.5 ：@提及解析（权限校验 + 非成员过滤） ==========
            // 必须在 save 之前：解析结果写进实体的 at_user_ids/at_all，与消息同一条 INSERT 落库。
            mentionService.resolveForSend(message, chatType,
                    command.atUserIds() == null ? List.of() : command.atUserIds(),
                    Boolean.TRUE.equals(command.atAll()), userIdStr);

            // ========== 5. P2-17：生成会话级序列号 ==========
            Long conversationSeq = messageRepository.getNextConversationSeq(sessionId);
            message.setConversationSeq(conversationSeq);

            // ========== 6. 核心落库（事务内） ==========
            messageRepository.save(message);
            msgId = message.getMsgId();

            // ========== 6.5 ：提及明细落库（与消息同事务） ==========
            // 会话行的 mention_unread 自增不在此处，由 ImChatSessionWriter 与会话 upsert 同批处理，
            // 避免「会话行还没建出来 → 提及计数丢失」。
            mentionService.persistMentions(message, chatType, fromUsername);

            // ========== 6.6 ：群聊附件归档到群文件夹（事务内） ==========
            // 图片/视频/文件消息在落库后，同时登记到建群时绑定的文件管理目录；
            // 归档内部已做异常兜底，失败只告警，不会回滚或阻断消息发送。
            if ("group".equals(chatType)) {
                groupFileService.archive(message.getContentType(), toUserId,
                        message.getFileName(), message.getFileUrl(), message.getFileSize(),
                        userIdStr, fromUsername);
            }

            // ========== 7. 更新会话（事务内） ==========
            chatSessionWriter.writeSenderAndReceiver(userId, toUserId, command.type(), message);

            // ========== 8. 记录发送成功 ==========
            monitorService.recordSend(userId);
            success = true;

            // ========== 9. 失效聊天记录缓存（双向失效） ==========
            messageCacheService.invalidateChatHistoryBoth(userIdStr, toUserId, chatType);

            // ========== 10. Outbox 事件与消息同事务 + 提交后派发 ==========
            // 审计/三通道推送/群成员未读全部由 Outbox 事件在事务提交后驱动，
            // 回滚不产生事件，杜绝幽灵审计与「推了但库里没有」。
            MessageDTO messageDTO = toMessageDTO(message, userIdStr);
            insertSendOutboxEvents(message, messageDTO, clientMsgId, sessionId,
                    userIdStr, fromUsername, toUserId, chatType, startTime);
            registerOutboxDispatchAfterCommit();

            log.info("[Message] 发送消息成功: from={}, to={}, sessionId={}, msgId={}, cost={}ms",
                    userIdStr, toUserId, sessionId, msgId, System.currentTimeMillis() - startTime);

            return messageDTO;

        } catch (Exception e) {
            long cost = System.currentTimeMillis() - startTime;
            monitorService.recordSendPerformance(msgId, userIdStr, toUserId, cost, false);
            // 落库失败释放幂等键，允许客户端立即重试
            if (idempotencyAcquired && clientMsgId != null) {
                idempotencyService.release(clientMsgId);
            }
            // 并发重发在自旋窗口内仍未查到对手已提交的消息（幂等拒绝）或参数校验不通过：
            // 属客户端请求问题，记 WARN 不带堆栈，不再当作服务端 ERROR 刷屏。
            if (e instanceof IllegalArgumentException
                    || (e instanceof IllegalStateException && "重复的消息请求".equals(e.getMessage()))) {
                log.warn("[Message] 拒绝发送请求: clientMsgId={}, err={}, cost={}ms", clientMsgId, e.getMessage(), cost);
            } else {
                log.error("[Message] 发送消息失败: from={}, to={}, err={}, cost={}ms",
                        userIdStr, toUserId, e.getMessage(), cost, e);
            }
            throw e;
        }
    }

    /**
     * 服务端代发好友文本消息（系统账号 → 指定用户，无登录上下文）。
     * <p>
     * 与 {@link #sendMessage} 共用落库/会话/缓存/推送链路，但去掉仅适用于真人客户端的环节：
     * 幂等防重（无 clientMsgId）、群权限校验、敏感词过滤（文案为服务端标准模板）、
     * @提及解析、群文件归档、审计日志。发送人/昵称由参数传入，异步线程可安全调用。
     * <p>
     * REQUIRES_NEW 独立事务：本条消息失败只回滚自身，不把调用方（如流程通知桥/主业务）事务标记回滚；
     * 实时推送注册在本事务 afterCommit，落库提交后才推，避免推了但库里没有。
     */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public MessageDTO sendServerFriendMessage(String fromUserId, String fromUsername, String toUserId, String content) {
        long startTime = System.currentTimeMillis();
        // 会话 ID 与真人私聊同一口径（数字 ID 排序拼接），保证助手会话出现在接收人会话列表
        String sessionId = buildChatSessionId(fromUserId, toUserId, "friend");
        ImMessage message = new ImMessage();
        message.setId(UUID.randomUUID().toString());
        message.setSessionId(sessionId);
        message.setFromUserId(fromUserId);
        message.setFromUsername(fromUsername);
        message.setToUserId(toUserId);
        message.setContent(content);
        message.setContentType(parseContentType("text"));
        message.setType("friend");
        message.setCreateBy(fromUserId);
        message.setCreateTime(LocalDateTime.now());
        // 会话级序列号：前端按此排序/补拉缺口，与真人消息同一生成器
        message.setConversationSeq(messageRepository.getNextConversationSeq(sessionId));
        messageRepository.save(message);
        // 会话行 upsert + 接收人未读自增（与真人发送同一写入器）
        chatSessionWriter.writeSenderAndReceiver(Long.valueOf(fromUserId), toUserId, "friend", message);
        // 双向失效聊天历史缓存，接收人拉历史立即见新消息
        messageCacheService.invalidateChatHistoryBoth(fromUserId, toUserId, "friend");
        MessageDTO messageDTO = toMessageDTO(message, fromUserId);
        // 事务提交后由 Outbox 派发器执行三通道实时推送（WebSocket/SSE/Polling）+ 移动端端口。
        // 代发无审计、无群未读；clientMsgId 为空，适配器以 msgId 兜底唯一键。
        insertPushOutboxEvent(message, messageDTO, null, fromUserId, toUserId, "friend", startTime);
        registerOutboxDispatchAfterCommit();
        log.info("[Message] 服务端代发好友消息成功: from={}, to={}, sessionId={}, msgId={}, cost={}ms",
                fromUserId, toUserId, sessionId, message.getMsgId(), System.currentTimeMillis() - startTime);
        return messageDTO;
    }

    /**
     * 事务提交后异步补推（幂等命中已有消息时专用）。
     * 新发送的推送/审计/群未读走 Outbox 事件；补推只重发实时通道，
     * 不重复落审计、不重复加群未读（原消息的 Outbox 事件已负责）。
     */
    private void doAsyncPushAfterCommit(MessageDTO messageDTO, String toUserId,
                                        String fromUserId, long startTime, String chatType) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 无事务（如某些补偿路径）：直接调度
            dispatchAfterCommitWork(messageDTO, toUserId, fromUserId, startTime, chatType);
            return;
        }
        TransactionSynchronizationManager
            .registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchAfterCommitWork(messageDTO, toUserId, fromUserId, startTime, chatType);
                }
            });
    }

    private void dispatchAfterCommitWork(MessageDTO messageDTO, String toUserId,
                                         String fromUserId, long startTime, String chatType) {
        try {
            pushService.pushWithFallbackAsync(messageDTO, toUserId);
            long cost = System.currentTimeMillis() - startTime;
            monitorService.recordSendPerformance(
                    messageDTO.getMsgId(), fromUserId, toUserId, cost, true);
        } catch (Exception e) {
            log.warn("[Message] 异步推送调度异常: msgId={}, err={}",
                    messageDTO.getMsgId(), e.getMessage());
            monitorService.recordOfflineFallback(messageDTO.getMsgId(), toUserId);
            try {
                messageEndpointService.replayOffline(toUserId);
            } catch (Exception ex) {
                log.error("[Message] 离线补偿失败: toUserId={}, err={}",
                        toUserId, ex.getMessage());
            }
        }

        // 把同一条消息额外推给移动端（appfa）实时通道。
        // 数据已统一在 im_message，这里只做推送、不写库，因此不存在回环与重复入库风险。
        ImAppfaPushPort appfaPushPort = appfaPushPortProvider.getIfAvailable();
        if (appfaPushPort != null) {
            try {
                appfaPushPort.push(messageDTO, chatType);
            } catch (Exception e) {
                log.warn("[Message] 移动端实时推送失败: msgId={}, err={}", messageDTO.getMsgId(), e.getMessage());
            }
        }
    }

    /**
     * 与消息 INSERT 同事务写入三类 Outbox 事件：审计、推送、群未读（仅群聊）。
     * payload 字段口径与 ImMessageOutboxDispatcher 各 handler 一一对应。
     */
    private void insertSendOutboxEvents(ImMessage message, MessageDTO messageDTO, String clientMsgId,
                                        String sessionId, String fromUserId, String fromUsername,
                                        String toUserId, String chatType, long startTime) {
        String tenantId = TenantHelper.getTenantIdOrDefault();
        String msgId = message.getMsgId();

        JSONObject audit = new JSONObject();
        audit.put("msgId", msgId);
        audit.put("clientMsgId", clientMsgId);
        audit.put("sessionId", sessionId);
        audit.put("fromUserId", fromUserId);
        audit.put("fromUsername", fromUsername);
        audit.put("toUserId", toUserId);
        audit.put("content", message.getContent());
        audit.put("contentType", message.getContentType().toString());
        // 审计沿用旧直调口径：原始 type（未归一化），与 logMessageSend 历史行为一致
        audit.put("chatType", message.getType());
        outboxPort.insertInTx(tenantId, msgId, clientMsgId,
                ImMessageOutboxDispatcher.EVENT_AUDIT_SEND, toUserId, audit.toJSONString());

        insertPushOutboxEvent(message, messageDTO, clientMsgId, fromUserId, toUserId, chatType, startTime);

        if ("group".equals(chatType) && toUserId != null && !toUserId.isBlank()) {
            JSONObject unread = new JSONObject();
            unread.put("msgId", msgId);
            unread.put("groupId", toUserId);
            unread.put("fromUserId", fromUserId);
            outboxPort.insertInTx(tenantId, msgId, clientMsgId,
                    ImMessageOutboxDispatcher.EVENT_GROUP_UNREAD, toUserId, unread.toJSONString());
        }
    }

    /** 推送事件（SEND_PUSH）：messageDTO 整体序列化，派发器反序列化后走三通道 + appfa。 */
    private void insertPushOutboxEvent(ImMessage message, MessageDTO messageDTO, String clientMsgId,
                                       String fromUserId, String toUserId, String chatType, long startTime) {
        JSONObject push = new JSONObject();
        push.put("messageDTO", messageDTO);
        push.put("toUserId", toUserId);
        push.put("fromUserId", fromUserId);
        push.put("startTime", startTime);
        push.put("chatType", chatType);
        outboxPort.insertInTx(TenantHelper.getTenantIdOrDefault(), message.getMsgId(), clientMsgId,
                ImMessageOutboxDispatcher.EVENT_SEND_PUSH, toUserId, push.toJSONString());
    }

    /** 事务提交后触发 Outbox 派发；异步调度失败回退当前线程同步派发，不丢事件。 */
    private void registerOutboxDispatchAfterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            dispatchOutboxSafely();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                dispatchOutboxSafely();
            }
        });
    }

    private void dispatchOutboxSafely() {
        try {
            outboxDispatcher.dispatchAsync();
        } catch (Exception e) {
            log.warn("[IM-OUTBOX] 异步派发调度失败，回退当前线程派发: {}", e.getMessage());
            outboxDispatcher.dispatchDue();
        }
    }

    private String buildChatSessionId(String userId, String toUserId, String type) {
        return ImChatSession.buildSessionId(userId, toUserId, type);
    }

    private String normalizeChatType(String type) {
        return ChatType.fromRawType(type).code();
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return null;
    }

    private static String firstNonBlank(String a, String b, String c) {
        String ab = firstNonBlank(a, b);
        if (ab != null) return ab;
        if (c != null && !c.isBlank()) return c.trim();
        return null;
    }

    /**
     * G1-2 修复：幂等键竞争时等待对手事务提交后重查已落库消息。
     * <p>
     * 场景：请求 B 与请求 A 携带同一 clientMsgId 并发，B 的 SETNX 失败（A 持有键），
     * 但 A 的事务尚未提交、DB 查不到。立即判定重复会误拒有效请求。
     * 本方法在有限窗口内多次重查（默认 5 次 x 100ms），命中即判定为幂等重复；
     * 仍查不到说明锁被异常请求占用（如 Redis 故障窗口），交由 DB UNIQUE 约束兜底。
     */
    private Optional<ImMessage> spinFindByClientMsgId(String clientMsgId) {
        final int maxAttempts = 5;
        final long sleepMs = 100L;
        Optional<ImMessage> existing = messageRepository.findByClientMsgId(clientMsgId);
        for (int i = 0; i < maxAttempts && existing.isEmpty(); i++) {
            try {
                Thread.sleep(sleepMs);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
            existing = messageRepository.findByClientMsgId(clientMsgId);
        }
        return existing;
    }

    /**
     * 群读接口授权：当前用户必须是群成员（不校验禁言）。
     */
    private void assertGroupMember(String userIdStr, String groupId) {
        if (groupId == null || groupId.isBlank()) {
            throw new IllegalArgumentException("群ID无效");
        }
        try {
            List<String> memberIds = groupApplicationService.resolveMemberIds(groupId);
            if (memberIds == null || !memberIds.contains(userIdStr)) {
                throw new IllegalArgumentException("您不是该群成员");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Message] 群成员校验失败: userId={}, groupId={}, err={}",
                    userIdStr, groupId, e.getMessage());
            throw new RuntimeException("群成员校验失败");
        }
    }

    /**
     * P1-11优化：校验群消息发送权限
     * 检查发送者是否是群成员，以及是否被禁言
     */
    private void validateGroupMessagePermission(String userIdStr, String groupId) {
        try {
            // 只查当前发送人的一行成员记录，避免每条群消息全量拉取成员。
            // 群不存在、已退群/被踢都会查不到记录，统一按“不是群成员”处理。
            ImGroupMember selfMember = groupMemberRepository
                .findByGroupIdAndUserId(groupId, userIdStr)
                .orElseThrow(() -> new IllegalArgumentException("您不是该群成员，无法发送消息"));

            // 检查是否被禁言（永久禁言与限时禁言都在 isEstoppel/禁言截止时间上体现）
            if (selfMember.isEstoppel()) {
                throw new IllegalArgumentException("您已被禁言，无法发送消息");
            }

            // 全员禁言校验。仅当群开启全员禁言时才多查一次群主键，
            // 普通情况不产生额外查询；群主/管理员不受限制。
            ImGroup group = groupRepository.findById(groupId).orElse(null);
            if (group != null && group.isAllMuted() && !group.canMemberSend(selfMember)) {
                throw new IllegalArgumentException("群已开启全员禁言，仅群主和管理员可发言");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Message] 群消息权限校验失败: userId={}, groupId={}, err={}", 
                    userIdStr, groupId, e.getMessage());
            throw new RuntimeException("群消息权限校验失败");
        }
    }

    @Override
    public List<MessageDTO> getChatHistory(String toUserId, String type, String msgId, Integer limit) {
        return getChatHistory(toUserId, type, msgId, limit, "before");
    }

    @Override
    public List<MessageDTO> getChatHistory(String toUserId, String type, String msgId, Integer limit, String direction) {
        Long userId = getCurrentUserId();
        if (userId == null) return List.of();

        if (toUserId == null || toUserId.isBlank()) return List.of();

        // 20261219-chenweihua：limit 直接来自请求参数，此前不设上限，
        // 传大值即可放大 SQL、整页 JSON 序列化与 toMessageDTO 的内存开销（前端实际只用 20~100）。
        int l = Math.min(Math.max(limit != null ? limit : 50, 1), MAX_HISTORY_LIMIT);
        String chatType = normalizeChatType(type);
        String userIdStr = String.valueOf(userId);
        boolean after = direction != null && "after".equalsIgnoreCase(direction.trim());

        // 群历史必须是成员；私聊 sessionId 解析侧已校验参与者
        if ("group".equals(chatType)) {
            assertGroupMember(userIdStr, toUserId);
        }

        // after 方向：直接查库（缓存是最近页快照，不适合做缺口游标）
        if (after) {
            if (msgId == null || msgId.isBlank()) {
                // 无游标时退化为最近 N 条
                List<ImMessage> latest = messageRepository.findHistory(userIdStr, toUserId, chatType, null, l);
                return latest.stream().map(m -> toMessageDTO(m, userIdStr)).toList();
            }
            List<ImMessage> newer = messageRepository.findHistoryAfter(userIdStr, toUserId, chatType, msgId, l);
            return newer.stream().map(m -> toMessageDTO(m, userIdStr)).toList();
        }

        // ========== before：先查缓存 ==========
        List<Object> cached;
        try {
            cached = messageCacheService.getCachedChatHistory(userIdStr, toUserId, chatType);
        } catch (Exception e) {
            // 【2026-08-08 防御】缓存读 cast 异常时清理缓存并回退 DB，不要让单条缓存把整个接口挂掉
            log.warn("[Cache] 聊天记录缓存 cast 异常，失效并回退 DB: userId={}, toUserId={}, type={}, err={}",
                    userIdStr, toUserId, chatType, e.getMessage());
            messageCacheService.invalidateChatHistory(userIdStr, toUserId, chatType);
            cached = null;
        }
        if (cached != null && !cached.isEmpty() && (msgId == null || msgId.isBlank())) {
            log.debug("[Cache] 命中聊天记录缓存: userId={}, toUserId={}, type={}, count={}",
                    userIdStr, toUserId, chatType, cached.size());
            List<MessageDTO> filtered;
            try {
                filtered = cached.stream()
                    .filter(obj -> obj instanceof MessageDTO)
                    .map(obj -> (MessageDTO) obj)
                    .toList();
            } catch (ClassCastException cce) {
                // 【2026-08-08 防御】cache 里存在错类型数据（比如 String 字段被反序列化成 List），清理缓存走 DB
                log.warn("[Cache] 聊天记录缓存元素类型异常，失效并回退 DB: userId={}, toUserId={}, type={}, err={}",
                        userIdStr, toUserId, chatType, cce.getMessage());
                messageCacheService.invalidateChatHistory(userIdStr, toUserId, chatType);
                // 走 DB 分支
                List<ImMessage> dbMessages = messageRepository.findHistory(userIdStr, toUserId, chatType, msgId, l);
                List<MessageDTO> dbResult = dbMessages.stream().map(m -> toMessageDTO(m, userIdStr)).toList();
                if (!dbResult.isEmpty()) {
                    messageCacheService.cacheChatHistory(userIdStr, toUserId, chatType, (List<?>) dbResult, 300L);
                }
                return dbResult;
            }
            if (!filtered.isEmpty()) {
                return filtered;
            }
        }

        // ========== 2. 缓存未命中，查数据库 ==========
        List<ImMessage> messages = messageRepository.findHistory(userIdStr, toUserId, chatType, msgId, l);

        List<MessageDTO> result = messages.stream()
            .map(m -> toMessageDTO(m, userIdStr))
            .toList();

        // ========== 3. 写入缓存（5分钟TTL） ==========
        if (!result.isEmpty() && (msgId == null || msgId.isBlank())) {
            messageCacheService.cacheChatHistory(userIdStr, toUserId, chatType, (List<?>) result, 300L);
            log.debug("[Cache] 写入聊天记录缓存: userId={}, toUserId={}, type={}, count={}",
                    userIdStr, toUserId, chatType, result.size());
        }

        return result;
    }

    @Override
    public List<MessageDTO> getUserChatlog(String id, String type, String stateDate, String endDate, Integer limit) {
        Long userId = getCurrentUserId();
        if (userId == null) return List.of();

        if (id == null || id.isBlank()) return List.of();

        int l = limit != null && limit > 0 ? limit : 50;
        String chatType = normalizeChatType(type);
        List<ImMessage> messages = messageRepository.findHistory(String.valueOf(userId), id, chatType, null, l);

        return messages.stream()
            .map(m -> toMessageDTO(m, String.valueOf(userId)))
            .toList();
    }

    @Override
    public void markAsRead(String fromUserId, String type) {
        // PC 主链路：读者取 Sa-Token 登录上下文，逻辑统一收敛到 3 参重载（避免两套已读实现漂移）
        Long userId = getCurrentUserId();
        if (userId == null) return;
        markAsRead(String.valueOf(userId), fromUserId, type);
    }

    @Override
    public void markAsRead(String readerUserId, String fromUserId, String type) {
        // 显式读者重载，供 /fa 兼容层（appfa 移动端）委托调用；
        // 非数字读者 ID 直接跳过（防御式，不影响 PC 主链路）
        if (readerUserId == null || readerUserId.isBlank()) return;
        Long userId;
        try {
            userId = Long.parseLong(readerUserId.trim());
        } catch (NumberFormatException e) {
            log.warn("[Message] 标记已读跳过：readerUserId 非法 {}", readerUserId);
            return;
        }
        String userIdStr = String.valueOf(userId);
        String chatType = normalizeChatType(type);
        log.info("[Message] 标记已读: userId={}, fromUserId={}, type={}", userIdStr, fromUserId, chatType);

        // 构建会话ID（与落库 session_id 一致；私聊是双方有序拼接，群聊是 groupId）
        String sessionId = buildChatSessionId(userIdStr, fromUserId, chatType);
        if (sessionId == null || sessionId.isBlank()) {
            log.warn("[Message] 标记已读跳过：sessionId 无效 userId={}, peer={}", userIdStr, fromUserId);
            return;
        }

        // 更新数据库（必须用真实 sessionId，不能传 peerId）
        messageRepository.markSessionAsRead(sessionId, userId, chatType);

        // 私聊已读 → 镜像读掉「该发送人发给读者」的 OA 流程通知（待办 201 / 抄送 204）。
        // 典型场景：助手账号推送的流程通知在 IM 会话里被阅读，通知中心 fe_oa_notice 对应行也要变已读，
        // 否则通知页角标不减。SQL 天然只命中助手镜像行（普通好友没有 201/204 通知行，UPDATE 影响 0 行）。
        // 联动失败仅告警，不阻断 IM 已读主链路。
        if ("friend".equals(chatType)) {
            try {
                sysNoticeRepository.markFlowNoticesReadBySender(userIdStr, fromUserId);
            } catch (Exception e) {
                log.warn("[Message] OA 流程通知镜像已读失败（不影响 IM 已读）: userId={}, fromUserId={}, error={}",
                        userIdStr, fromUserId, e.getMessage());
            }
        }

        // Sprint C: 更新会话读游标
        try {
            List<ImMessage> recentMessages = messageRepository.findHistory(userIdStr, fromUserId, chatType, null, 1);
            if (!recentMessages.isEmpty()) {
                ImMessage latestMessage = recentMessages.get(0);
                Long conversationSeq = latestMessage.getConversationSeq();
                String msgId = latestMessage.getMsgId();
                conversationReadCursorService.markMessageAsRead(userId, sessionId, conversationSeq, msgId);
            }
        } catch (Exception e) {
            log.warn("[Message] 更新读游标失败: userId={}, sessionId={}, error={}", userId, sessionId, e.getMessage());
        }

        // 会话级已读：未读缓存直接清零（原先只 decrement 1，多未读会漂）
        messageCacheService.cacheUnreadCount(userIdStr, sessionId, 0);
        log.debug("[Message] 清空 Redis 未读计数: userId={}, sessionId={}", userIdStr, sessionId);

        // is_read / readState 已变：历史缓存必须失效，否则 5 分钟内仍见旧 readState
        invalidateHistoryCache(userIdStr, fromUserId, chatType);

        // 进入会话即「有人@我」一并清零，与未读数同一口径收口，
        // 否则会出现未读为 0 但红点还在的对不齐状态。
        mentionService.clearMentions(userIdStr, sessionId, fromUserId, chatType);

        // 主动向消息发送方推送已读回执，并按消息写入 readRecord
        pushReadReceipt(userIdStr, fromUserId, chatType);
    }

    /**
     * 20261204-chenweihua：可视即已读 —— 只把前端真正看到的消息置为已读。
     * <p>
     * 与 {@link #markAsRead(String, String)} 的区别：那个是会话级（一次把整个会话标完），
     * 用户在长会话里没滚到的历史消息也会被算作已读；这里按 msgId 精确置读，
     * 并按「还剩多少没读」回写 im_session.unread_count，回执也只推本次真读掉的那几条。
     *
     * @return 会话剩余未读条数，前端用它覆盖本地角标（以库为准，避免本地估算漂移）
     */
    @Override
    public long markMessagesAsRead(String fromUserId, String type, List<String> msgIds) {
        Long userId = getCurrentUserId();
        if (userId == null || fromUserId == null || fromUserId.isBlank() || msgIds == null || msgIds.isEmpty()) {
            return 0L;
        }
        String userIdStr = String.valueOf(userId);
        String peerId = fromUserId.trim();
        String chatType = normalizeChatType(type);

        // msgIds 来自前端：清洗空值、去重、限制单批条数，避免一次请求拼出无限长的 IN
        final int maxBatch = 200;
        List<String> ids = msgIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .map(String::trim)
                .distinct()
                .limit(maxBatch)
                .toList();
        if (ids.isEmpty()) {
            return 0L;
        }

        String sessionId = buildChatSessionId(userIdStr, peerId, chatType);
        if (sessionId == null || sessionId.isBlank()) {
            log.warn("[Message] 可视已读跳过：sessionId 无效 userId={}, peer={}", userIdStr, peerId);
            return 0L;
        }

        // 只置读本次上报的消息；SQL 已按 session_id + 收件人/发送人限定，不会越权置读别人的会话
        int updated = messageRepository.markMessagesAsRead(sessionId, userId, chatType, ids);
        if (updated <= 0) {
            // 没有新读的消息：滚动会反复上报同一批，也可能上报的 msgId 与库里主键口径不一致。
            // 高频路径优化：会话未读已经是 0 时直接返回，不再跑一次 COUNT + UPDATE
            // （用户反复滚动已读区域时，这里每次上报都会命中，属于最热的空转分支）。
            var sessionOpt = chatSessionRepository.findByUserAndTarget(userIdStr, peerId, ChatType.fromCode(chatType));
            if (sessionOpt.isPresent() && sessionOpt.get().getUnRead() <= 0) {
                return 0L;
            }
            // 仍有未读，但本次没有置读任何行：按消息表重算并写回，避免 im_session.unread_count
            // 与 im_message.is_read 长期不一致 —— 那种不一致的表现就是「本页已清零、刷新又回弹」。
            long remaining = currentUnreadCount(userIdStr, userId, peerId, chatType, sessionId, 0);
            syncSessionUnread(userIdStr, peerId, chatType, sessionId, remaining);
            log.info("[Message] 可视已读(无新增): userId={}, sessionId={}, 上报={}, 剩余={}",
                    userIdStr, sessionId, ids.size(), remaining);
            return remaining;
        }

        invalidateHistoryCache(userIdStr, peerId, chatType);
        // 确有新读的消息才落已读记录 + 推回执，滚动重复上报不会打扰发送方
        recordAndPushVisibleRead(userIdStr, peerId, chatType, sessionId, ids);

        long remaining = currentUnreadCount(userIdStr, userId, peerId, chatType, sessionId, updated);
        syncSessionUnread(userIdStr, peerId, chatType, sessionId, remaining);
        log.info("[Message] 可视已读: userId={}, sessionId={}, 上报={}, 实读={}, 剩余={}",
                userIdStr, sessionId, ids.size(), updated, remaining);

        // 全部读完才清「有人@我」与 OA 流程通知镜像：还有没看到的未读就不该把提醒先清了
        if (remaining == 0) {
            try {
                mentionService.clearMentions(userIdStr, sessionId, peerId, chatType);
            } catch (Exception e) {
                log.warn("[Message] 可视已读清提及失败（不影响已读）: {}", e.getMessage());
            }
            if ("friend".equals(chatType)) {
                try {
                    sysNoticeRepository.markFlowNoticesReadBySender(userIdStr, peerId);
                } catch (Exception e) {
                    log.warn("[Message] OA 流程通知镜像已读失败（不影响 IM 已读）: {}", e.getMessage());
                }
            }
        }
        return remaining;
    }

    /**
     * 20261205-chenweihua：把会话未读数按消息表口径写回（im_session 列 + Redis 未读缓存）。
     * <p>
     * 写失败只记日志、不影响已读主流程：下一次可视上报还会再来校准一次，
     * 宁可角标暂时偏大，也不要因为缓存/DB 抖动把已读流程整条打断。
     */
    private void syncSessionUnread(String userIdStr, String peerId, String chatType, String sessionId, long remaining) {
        try {
            chatSessionRepository.setUnread(userIdStr, peerId, ChatType.fromCode(chatType), (int) remaining);
            messageCacheService.cacheUnreadCount(userIdStr, sessionId, remaining);
        } catch (Exception e) {
            log.warn("[Message] 回写未读数失败: userId={}, sessionId={}, err={}", userIdStr, sessionId, e.getMessage());
        }
    }

    /**
     * 20261204-chenweihua：算出会话当前「还剩多少条没看到」。
     * <p>
     * 私聊用消息表统计值（自愈式，不会因为长期减一而漂移）；
     * 群聊的 is_read 是全员共用一列、无法按成员统计，只能从会话未读里扣掉本次置读的条数。
     *
     * @param newlyRead 本次真正置读的条数（只读场景传 0）
     */
    private long currentUnreadCount(String readerId, Long readerPk, String peerId, String chatType,
                                    String sessionId, int newlyRead) {
        if ("group".equals(chatType)) {
            int current = chatSessionRepository.findByUserAndTarget(readerId, peerId, ChatType.fromCode(chatType))
                    .map(s -> s.getUnreadCount() == null ? 0 : s.getUnreadCount())
                    .orElse(0);
            return Math.max(0L, (long) current - newlyRead);
        }
        return messageRepository.countUnreadInSession(sessionId, readerPk, readerId, chatType);
    }

    /**
     * 20261204-chenweihua：为本次真读掉的消息写已读记录，并向发送方推 msg_state。
     * <p>
     * 回执里带 msgIds：前端只把这几条标为已读，不会像位点回执那样顺带把更早的消息也算成已读。
     */
    private void recordAndPushVisibleRead(String readerId, String peerId, String chatType,
                                          String sessionId, List<String> msgIds) {
        try {
            List<ImMessage> messages = messageRepository.findByIds(msgIds);
            if (messages == null || messages.isEmpty()) return;

            String readerName;
            try {
                readerName = getCurrentUserName(Long.parseLong(readerId));
            } catch (Exception e) {
                readerName = "用户" + readerId;
            }

            ImMessage latest = null;
            for (ImMessage m : messages) {
                if (m == null || m.getMsgId() == null || m.getMsgId().isBlank()) continue;
                // 只对「别人发给我」的消息写已读记录（自己发的消息不存在「我读它」）
                if (readerId.equals(m.getFromUserId())) continue;
                readRecordService.recordRead(m.getMsgId(), readerId, readerName, null);
                if (latest == null || seqOf(m) > seqOf(latest)) latest = m;
            }
            if (latest == null) return;

            String endMsgId = latest.getMsgId();
            // 群聊回执只发给这条消息真正的发送者（群消息发送人各不相同）
            String receiptTarget = "group".equals(chatType) ? latest.getFromUserId() : peerId;
            if (receiptTarget == null || receiptTarget.isBlank() || receiptTarget.equals(readerId)) return;

            // 读游标推进到本次读到的最新一条，供后续会话同步判断「从哪儿开始补」
            try {
                conversationReadCursorService.markMessageAsRead(
                        Long.parseLong(readerId), sessionId, latest.getConversationSeq(), endMsgId);
            } catch (Exception e) {
                log.warn("[Message] 可视已读更新读游标失败: userId={}, sessionId={}, err={}", readerId, sessionId, e.getMessage());
            }

            try {
                auditLogService.logMessageRead(endMsgId, latest.getSessionId(), latest.getFromUserId(),
                        latest.getFromUsername(), readerId, readerName);
            } catch (Exception e) {
                log.debug("[Message] 可视已读审计日志写入跳过: {}", e.getMessage());
            }

            Map<String, Object> payload = new HashMap<>();
            payload.put("type", ImPushTypeConstants.MSG_STATE);
            payload.put("fromId", readerId);
            payload.put("id", readerId);
            payload.put("endMsgId", endMsgId == null ? "" : endMsgId);
            payload.put("msgIds", new ArrayList<>(msgIds));
            payload.put("toUserId", receiptTarget);
            if ("group".equals(chatType)) {
                payload.put("groupId", peerId);
                payload.put("sessionId", peerId);
                payload.put("sessionType", "group");
            }
            boolean delivered = realtimePushService.pushToUser(receiptTarget, payload);
            log.info("[Message] 可视已读回执已推送: reader={}, target={}, count={}, online={}",
                    readerId, receiptTarget, msgIds.size(), delivered);

            // 桥接移动端 appfa SSE 通道：App 端收到事件后按位点就地标已读
            ImAppfaPushPort appfaPort = appfaPushPortProvider.getIfAvailable();
            if (appfaPort != null) {
                appfaPort.pushReadReceipt(readerId, receiptTarget, peerId, chatType, endMsgId);
            }
        } catch (Exception e) {
            log.warn("[Message] 可视已读回执推送失败: reader={}, target={}, err={}", readerId, peerId, e.getMessage());
        }
    }

    /** 消息时间位点：优先会话序号，缺失时退化为发送时间，保证能挑出「最新一条」 */
    private long seqOf(ImMessage m) {
        if (m == null) return 0L;
        if (m.getConversationSeq() != null) return m.getConversationSeq();
        return m.getCreateTime() != null ? m.getCreateTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() : 0L;
    }

    /**
     * 失效某会话的 history 缓存（改动消息侧数据后都必须调用，否则 TTL 内读到旧行）。
     * <p>
     * 私聊：双方双向失效；群聊：失效操作者 + 全体成员（消息行双方/全员共用，
     * 已读与删除都是全局生效的，只失效一侧会让另一侧在 5 分钟内继续看到旧数据）。
     */
    private void invalidateHistoryCache(String operatorId, String peerId, String chatType) {
        messageCacheService.invalidateChatHistory(operatorId, peerId, chatType);
        if (!"group".equals(chatType)) {
            messageCacheService.invalidateChatHistory(peerId, operatorId, chatType);
            return;
        }
        try {
            List<String> memberIds = groupApplicationService.resolveMemberIds(peerId);
            if (memberIds == null || memberIds.isEmpty()) {
                // 成员解析失败时退化为近 50 条发信人
                List<ImMessage> recent = messageRepository.findHistory(operatorId, peerId, chatType, null, 50);
                Set<String> senders = new HashSet<>();
                for (ImMessage m : recent) {
                    String from = m.getFromUserId();
                    if (from != null && !from.isBlank() && !from.equals(operatorId)) {
                        senders.add(from);
                    }
                }
                for (String sender : senders) {
                    messageCacheService.invalidateChatHistory(sender, peerId, chatType);
                }
                return;
            }
            for (String memberId : memberIds) {
                if (memberId == null || memberId.isBlank() || memberId.equals(operatorId)) continue;
                messageCacheService.invalidateChatHistory(memberId, peerId, chatType);
            }
        } catch (Exception e) {
            log.debug("[Message] 群历史缓存失效跳过: peerId={}, err={}", peerId, e.getMessage());
        }
    }

    /**
     * 标记已读后向发送方推送 msg_state 回执，并落一条已读记录。
     * <p>
     * 回执位点 endMsgId 取会话最新一条消息：前端收到后把该位点（含）之前的消息都标为已读，
     * 与微信/企微"读到哪儿"的语义一致，也避免逐条发回执把通道打满。
     *
     * @param readerId 读者（当前登录用户）
     * @param peerId   对方用户ID / 群ID
     * @param chatType friend / group
     */
    private void pushReadReceipt(String readerId, String peerId, String chatType) {
        try {
            // 取最近一批对方发来的消息，按 msgId 写入已读记录（供 readInfo / 气泡回执）
            List<ImMessage> recent = messageRepository.findHistory(readerId, peerId, chatType, null, 50);
            if (recent.isEmpty()) {
                log.debug("[Message] 会话无消息，跳过回执: readerId={}, peerId={}", readerId, peerId);
                return;
            }
            String readerName;
            try {
                readerName = getCurrentUserName(Long.parseLong(readerId));
            } catch (Exception e) {
                readerName = "用户" + readerId;
            }

            ImMessage lastFromPeer = null;
            for (ImMessage m : recent) {
                if (m.getMsgId() == null || m.getMsgId().isBlank()) continue;
                if (m.getFromUserId() == null || m.getFromUserId().equals(readerId)) continue;
                readRecordService.recordRead(m.getMsgId(), readerId, readerName, null);
                if (lastFromPeer == null) {
                    // findHistory 多为时间倒序：第一条对方消息即最新
                    lastFromPeer = m;
                }
            }
            if (lastFromPeer == null) {
                lastFromPeer = recent.get(0);
            }
            String endCid = lastFromPeer.getMsgId();

            // 群聊回执只发给这条消息真正的发送者
            String receiptTarget = "group".equals(chatType) ? lastFromPeer.getFromUserId() : peerId;
            if (receiptTarget == null || receiptTarget.isBlank() || receiptTarget.equals(readerId)) {
                return;
            }

            auditLogService.logMessageRead(
                    endCid,
                    lastFromPeer.getSessionId(),
                    lastFromPeer.getFromUserId(),
                    lastFromPeer.getFromUsername(),
                    readerId,
                    readerName
            );

            Map<String, Object> readStateMsg;
            if ("group".equals(chatType)) {
                readStateMsg = Map.ofEntries(
                        Map.entry("type", ImPushTypeConstants.MSG_STATE),
                        Map.entry("fromId", readerId),
                        Map.entry("id", readerId),
                        Map.entry("endMsgId", endCid == null ? "" : endCid),
                        Map.entry("toUserId", receiptTarget),
                        Map.entry("groupId", peerId),
                        Map.entry("sessionId", peerId),
                        Map.entry("sessionType", "group")
                );
            } else {
                readStateMsg = Map.ofEntries(
                        Map.entry("type", ImPushTypeConstants.MSG_STATE),
                        Map.entry("fromId", readerId),
                        Map.entry("id", readerId),
                        Map.entry("endMsgId", endCid == null ? "" : endCid),
                        Map.entry("toUserId", receiptTarget)
                );
            }
            boolean delivered = realtimePushService.pushToUser(receiptTarget, readStateMsg);
            log.info("[Message] 已读回执已推送: reader={}, target={}, endCid={}, online={}",
                    readerId, receiptTarget, endCid, delivered);

            // 桥接移动端 appfa SSE 通道（同为单点推送，受众与 PC 回执一致），
            // App 端收到 contentType=msg_state 事件即就地标记已读，无需重拉历史
            ImAppfaPushPort appfaPort = appfaPushPortProvider.getIfAvailable();
            if (appfaPort != null) {
                appfaPort.pushReadReceipt(readerId, receiptTarget, peerId, chatType, endCid);
            }
        } catch (Exception e) {
            log.warn("[Message] 已读回执推送失败（不影响已读主流程）: reader={}, peer={}, err={}",
                    readerId, peerId, e.getMessage());
        }
    }

    @Override
    public void withdrawMessage(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new RuntimeException("用户未登录");
        log.info("[Message] 撤回消息: msgId={}, userId={}", msgId, userId);

        Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
        if (messageOpt.isEmpty()) {
            // 20261228 修复：客户端在发送回包前点撤回，带的是本地占位 ID(local_<ts>)，
            // 该值发送时已作为 clientMsgId 落库，按 clientMsgId 兜底解析到真实消息再继续撤回。
            messageOpt = messageRepository.findByClientMsgId(msgId);
        }
        if (messageOpt.isEmpty()) {
            throw new IllegalArgumentException("消息不存在");
        }
        ImMessage message = messageOpt.get();
        String canonicalMsgId = message.getMsgId();
        String uid = String.valueOf(userId);
        // 原来这里硬写「发送者==本人」，把 withdrawService.hasWithdrawPermission
        // 的群主/管理员代撤回判据挡在了外面（群消息永远撤不掉别人的）。
        // 权限口径统一交给 withdrawService，本方法只保留「消息存在/时间窗口/是否已撤回」这些前置校验。
        if (!withdrawService.hasWithdrawPermission(canonicalMsgId, userId)) {
            throw new IllegalArgumentException("只能撤回自己发送的消息（群聊允许群主与管理员代撤回）");
        }
        if (!withdrawService.isWithinWithdrawWindow(canonicalMsgId)) {
            throw new IllegalArgumentException("已超过可撤回时间");
        }
        if (withdrawService.isWithdrawn(canonicalMsgId)) {
            throw new IllegalArgumentException("消息已撤回");
        }

        auditLogService.logMessageWithdraw(
                canonicalMsgId,
                message.getSessionId(),
                uid,
                getCurrentUserName(userId)
        );

        boolean ok = withdrawService.withdrawMessage(new MessageWithdrawDTO(canonicalMsgId, userId, null, message.getSessionId()));
        if (!ok) {
            throw new IllegalArgumentException("撤回失败");
        }
    }

    @Override
    public long getUnreadCount() {
        Long userId = getCurrentUserId();
        if (userId == null) return 0;
        return messageRepository.countUnread(String.valueOf(userId));
    }

    /**
     * 查询消息已读详情。
     * <p>
     * 原实现直接 {@code return List.of()}，接口形同虚设——
     * 前端点开"谁读过这条消息"永远拿到空数组。现改为从 {@link ImReadRecordService} 读已读人集合。
     * <p>
     * 入参 ids 支持逗号分隔（兼容中英文逗号），返回顺序与入参一致。
     */
    @Override
    public List<Map<String, Object>> getMsgReadInfo(String ids) {
        if (ids == null || ids.isBlank()) return List.of();
        Long userId = getCurrentUserId();
        if (userId == null) return List.of();
        String uid = String.valueOf(userId);
        List<String> requested = Arrays.stream(ids.split("[,，]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
        if (requested.isEmpty()) return List.of();
        // ids 是前端传的逗号分隔串，没有长度上限。超量会先拼出同规模的 SQL IN，
        // 再把每条消息的已读人展开成同规模的 Redis 查询，故在此截断。
        if (requested.size() > MAX_READ_INFO_BATCH) {
            log.warn("[Message] 已读详情批量超限被截断: user={}, requested={}, cap={}",
                    uid, requested.size(), MAX_READ_INFO_BATCH);
            requested = requested.subList(0, MAX_READ_INFO_BATCH);
        }
        List<String> msgIds = requested;
        if (msgIds.isEmpty()) return List.of();
        // 一次 IN 查回所有消息，取代逐条 findById；
        // 权限校验仍逐条做（非参与者跳过并 warn），不因批量而放宽
        Map<String, ImMessage> messageById = new HashMap<>();
        for (ImMessage message : messageRepository.findByIds(msgIds)) {
            String id = message.getId();
            if (id != null && !id.isBlank()) {
                messageById.put(id, message);
            }
        }
        // 通过校验的消息才去读已读人，避免为无权限的消息付出 Redis 查询
        List<String> allowedIds = new ArrayList<>();
        for (String msgId : msgIds) {
            ImMessage message = messageById.get(msgId);
            if (message == null || !canViewMessageReadInfo(message, uid)) {
                log.warn("[Message] 已读详情拒绝非参与者: msgId={}, userId={}", msgId, uid);
                continue;
            }
            allowedIds.add(msgId);
        }
        if (allowedIds.isEmpty()) return List.of();

        // 前端 ReadReceipt 期望扁平的 ReadRecord[]（id/msgId/userId/userName/userAvatar/readTime），
        // 这里把多条消息的已读人拍平成一张表，直接对齐。
        Map<String, List<Map<String, Object>>> readersByMsgId = readRecordService.listReadersBatch(allowedIds);
        List<Map<String, Object>> result = new ArrayList<>();
        for (String msgId : allowedIds) {
            result.addAll(readersByMsgId.getOrDefault(msgId, List.of()));
        }
        return result;
    }

    /** 已读详情：仅会话参与者（私聊双方 / 群成员）可查，防 IDOR */
    private boolean canViewMessageReadInfo(ImMessage message, String uid) {
        if (uid == null || uid.isBlank() || message == null) return false;
        if (uid.equals(message.getFromUserId()) || uid.equals(message.getToUserId())) {
            return true;
        }
        if (message.getChatType() != null && message.getChatType() == 1) {
            try {
                String groupId = message.getToUserId() != null ? message.getToUserId() : message.getSessionId();
                assertGroupMember(uid, groupId);
                return true;
            } catch (Exception e) {
                return false;
            }
        }
        return false;
    }

    @Override
    public void deleteMessage(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null) return;
        Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
        if (messageOpt.isEmpty()) {
            log.warn("[Message] 删除跳过，消息不存在: msgId={}, userId={}", msgId, userId);
            return;
        }
        ImMessage message = messageOpt.get();
        String uid = String.valueOf(userId);
        boolean participant = uid.equals(message.getFromUserId()) || uid.equals(message.getToUserId());
        if (!participant && message.getChatType() != null && message.getChatType() == 1) {
            // 群消息：成员可删自己侧可见记录（软删整条需发送者或管理员；此处限发送者或 toUser 命中）
            try {
                assertGroupMember(uid, message.getToUserId() != null ? message.getToUserId() : message.getSessionId());
                participant = true;
            } catch (Exception e) {
                participant = false;
            }
        }
        if (!participant) {
            throw new IllegalArgumentException("无权删除该消息");
        }
        log.info("[Message] 删除消息: msgId={}, userId={}", msgId, userId);
        messageRepository.deleteById(msgId);

        // im_message 一条消息只有一行、收发双方共用，逻辑删除因此是全局生效的。
        // 删完要把两处口径一起收口，否则最长 5 分钟内（history 缓存 TTL）对方刷新仍会看到这条消息，
        // 且「有人@我」的红点会指向一条已被删除的消息：
        //   1) 会话历史缓存 —— 双方（群聊为全员）都要失效；
        //   2) 提及明细 + im_session.mention_unread —— 重算，红点才不会只加不减。
        String chatType = message.getType();
        invalidateHistoryCache(uid, sessionPeerOf(message, uid), chatType);
        mentionService.removeMessageMentions(msgId);
    }

    /**
     * 消息所属会话的「对端」：群聊取群 ID（to_user_id 为空时回落到 session_id），
     * 私聊取收发双方中不等于自己的那一个 —— 历史缓存键是 (userId, toUserId, type)，必须按同一条规则拼。
     */
    private String sessionPeerOf(ImMessage message, String selfId) {
        if ("group".equals(message.getType())) {
            return message.getToUserId() != null ? message.getToUserId() : message.getSessionId();
        }
        return selfId.equals(message.getFromUserId()) ? message.getToUserId() : message.getFromUserId();
    }

    @Override
    public MessageDTO getMessageById(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null) return null;
        Optional<ImMessage> opt = messageRepository.findById(msgId);
        if (opt.isEmpty()) return null;
        ImMessage m = opt.get();
        String uid = String.valueOf(userId);
        boolean allowed = uid.equals(m.getFromUserId()) || uid.equals(m.getToUserId());
        if (!allowed && m.getChatType() != null && m.getChatType() == 1) {
            try {
                String groupId = m.getToUserId() != null ? m.getToUserId() : m.getSessionId();
                assertGroupMember(uid, groupId);
                allowed = true;
            } catch (Exception e) {
                allowed = false;
            }
        }
        if (!allowed) {
            throw new IllegalArgumentException("无权查看该消息");
        }
        return toMessageDTO(m, uid);
    }

    @Override
    public String getRecentlyMsgDate(String id, String type) {
        Long userId = getCurrentUserId();
        if (userId == null) return null;
        if (id == null || id.isBlank()) return null;
        List<ImMessage> messages = messageRepository.findHistory(String.valueOf(userId), id, normalizeChatType(type), null, 1);
        if (messages.isEmpty()) return null;
        ImMessage last = messages.get(0);
        return last.getCreateTime() != null ? last.getCreateTime().toString() : null;
    }

    @Override
    public void clearSessionMessages(String sessionId, String type) {
        Long userId = getCurrentUserId();
        if (userId == null || sessionId == null || sessionId.isBlank()) return;
        String chatType = normalizeChatType(type);
        String uid = String.valueOf(userId);

        // 清空改成「只对清空者本人生效」，不再动消息行。
        // 原实现是对 im_message 软删（del_flag='2'），而一条消息在库里只有一行、私聊由收发双方共用、
        // 群聊由全群共用 —— 任何一个人点「清空」就把别人的聊天记录一起抹掉了，那是数据破坏。
        // 现在只在自己这一行的 im_session.clear_time 上盖时间水印，消息读取侧（历史/补拉/未读/搜索）
        // 按「查看者 + 该消息所属会话」过滤水印之前的行，别人的视图完全不受影响。
        // 收口仍然四步，且每一步都只针对自己：
        //   1) 盖水印：本会话对自己可见的历史归零；
        //   2) 会话历史缓存：只失效自己的 key（原先全员失效，也是「别人被清空」的一部分成因）；
        //   3) im_session.unread_count + 自己的 Redis 未读缓存：会话列表读的是存储列，清空即全量归零；
        //   4) 自己的提及明细 + mention_unread：否则「有人@我」列表与红点会指向已被自己清掉的消息。
        // 说明：单条删除只做 2) 与 4)，不做 3) —— 未读数需要按对端逐行减一，mapper 没有该能力，
        // 且对端一旦进入会话就会走 markAsRead 整体归零，属自愈。
        String peerId = resolveSessionPeerId(sessionId, uid, chatType);
        if (peerId == null) {
            // 解析不出对端（例如 sessionId 不是本会话成员）时不猜测键值，直接不动任何状态。
            log.warn("[Message] 清空聊天记录：无法解析会话对端，未做任何变更: userId={}, sessionId={}, type={}",
                userId, sessionId, chatType);
            return;
        }
        boolean marked = chatSessionRepository.markCleared(uid, peerId, ChatType.fromCode(chatType));
        if (!marked) {
            log.warn("[Message] 清空聊天记录：该用户在此会话无会话行，水印无处可记（消息不会被隐藏）: "
                + "userId={}, peerId={}, type={}", userId, peerId, chatType);
        }
        invalidateHistoryCache(uid, peerId, chatType);
        chatSessionRepository.clearUnread(uid, peerId, ChatType.fromCode(chatType));
        mentionService.clearMentions(uid, sessionId, peerId, chatType);
        messageCacheService.cacheUnreadCount(uid, sessionId, 0);
    }

    /**
     * 会话的「对端」ID：群聊即群 ID（也就是 sessionId）；
     * 私聊 sessionId 是双方 ID 的有序拼接（见 {@code buildChatSessionId}），对端取不等于自己的那一段。
     *
     * @return 解析不出对端时返回 null（调用方据此跳过对端相关的收口，不猜测键值）
     */
    private String resolveSessionPeerId(String sessionId, String selfId, String chatType) {
        if ("group".equals(chatType)) {
            return sessionId;
        }
        int idx = sessionId.lastIndexOf('_');
        if (idx <= 0 || idx >= sessionId.length() - 1) {
            log.warn("[Message] 私聊会话 ID 无法拆分对端，跳过缓存/未读收口: sessionId={}, userId={}", sessionId, selfId);
            return null;
        }
        String first = sessionId.substring(0, idx);
        String second = sessionId.substring(idx + 1);
        if (selfId.equals(first)) return second;
        if (selfId.equals(second)) return first;
        log.warn("[Message] 私聊会话 ID 不含当前用户，跳过缓存/未读收口: sessionId={}, userId={}", sessionId, selfId);
        return null;
    }

    private Long getCurrentUserId() {
        try {
            return securityUtil.getCurrentUserId();
        } catch (Exception e) {
            log.warn("[Message] 获取当前用户失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 获取当前登录用户的用户名
     * 合并转发时发送者显示"未知用户"问题
     */
    private String getCurrentUserName(Long userId) {
        try {
            String username = securityUtil.getCurrentUsername();
            log.debug("[Message] 获取当前用户名: userId={}, username={}", userId, username);
            if (username != null && !username.isBlank()) {
                return username;
            }
        } catch (Exception e) {
            log.warn("[Message] 获取当前用户名失败: userId={}, error={}", userId, e.getMessage());
        }
        // 如果获取失败，尝试通过用户服务查询
        return "用户" + userId;
    }

    private MessageDTO toMessageDTO(ImMessage m, String currentUserId) {
        if (m == null) return null;

        boolean isMine = currentUserId != null && currentUserId.equals(m.getFromUserId());
        boolean withdrawn = m.isWithdrawn();
        String contentType = withdrawn ? "withdraw" : getContentTypeStr(m.getContentType());
        String content = withdrawn ? "[撤回消息]" : m.getContent();

        String url = null;
        String fileUrl = null;
        JSONObject extDataJson = parseExtData(m.getExtendData());
        if (!withdrawn && ("IMAGE".equals(contentType) || "FILE".equals(contentType) || "VIDEO".equals(contentType) || "VOICE".equals(contentType))) {
            fileUrl = resolveMediaFileUrl(m, content, contentType, extDataJson);
            url = fileUrl;
            // 媒体消息对外 content 与 fileUrl 对齐（历史脏数据：content 可能是时长秒数）
            if (fileUrl != null && !fileUrl.isBlank()) {
                content = fileUrl;
            }
        }

        String fileName = withdrawn ? null : resolveFileName(m, content, extDataJson);
        Long fileSize = withdrawn ? null : resolveFileSize(m, extDataJson);
        Integer duration = withdrawn ? null : resolveDuration(m, contentType, m.getContent(), extDataJson);
        Object replyInfo = withdrawn ? null : extDataJson.get("replyInfo");

        return MessageDTO.builder()
            .msgId(m.getMsgId())
            .conversationSeq(m.getConversationSeq())
            .fromId(m.getFromUserId())
            .fromUsername(m.getFromUsername())
            .fromUserPhoto(m.getFromUserAvatar())
            .toUserId(m.getToUserId())
            // 群消息补发 groupId（= session_id）。群消息 to_user_id 为空，
            // 前端缺群ID时会退化成用发送人ID查群成员/@名册，导致「您不是该群成员」与提及不高亮。
            .groupId("group".equals(m.getType()) ? m.getSessionId() : null)
            .username(m.getFromUsername())
            .avatar(m.getFromUserAvatar())
            .type(m.getType())
            .content(content)
            .contentType(contentType)
            .url(url)
            .fileUrl(fileUrl)
            .fileName(fileName)
            .fileSize(fileSize)
            .duration(duration)
            .timestamp(m.getTimestamp())
            .sendTime(m.getCreateTime())
            // 返回权威已读状态（0=未读，1=已读），前端不再各猜各的。
            // readState 取自 im_message.is_read，天然表达「接收方是否已读」：
            // 自己发出的消息在对方未读时为 0（前端据此显示未读标记），对方已读后置 1。
            .readState(m.getReadState())
            .mine(isMine)
            .replyMsgId(withdrawn ? null : m.getQuoteId())
            .replyContent(withdrawn ? null : m.getQuoteContent())
            .replyInfo(replyInfo)
            .isWithdrawn(withdrawn ? "1" : "0")
            // @提及名单透传；是否@到由接收端比对自身 ID（推送体一次构造多端广播，
            // 服务端无法在共享载荷里写 per-recipient 判定）。撤回后不再暴露提及名单。
            .atUserIds(withdrawn ? List.of() : (m.getAtUserIds() == null ? List.of() : m.getAtUserIds()))
            .atAll(!withdrawn && m.isAtAll())
            .build();
    }

    @Override
    public void ackMessage(String msgId, String userId, String status) {
        messageStateService.ack(msgId, userId, status);
    }

    @Override
    public MessageSearchPageDTO searchMessages(String keyword, String toUserId, String type,
                                               String fromUserId, Long startTime, Long endTime,
                                               int page, int pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return MessageSearchPageDTO.builder()
                    .keyword(keyword)
                    .totalCount(0)
                    .page(Math.max(page, 1))
                    .pageSize(Math.min(Math.max(pageSize, 1), 100))
                    .results(List.of())
                    .build();
        }
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("关键词不能为空");
        }
        String userIdStr = String.valueOf(userId);
        String chatType = normalizeChatType(type);
        String sessionId = null;
        if (toUserId != null && !toUserId.isBlank()) {
            sessionId = buildChatSessionId(userIdStr, toUserId.trim(), chatType);
            if ("group".equals(chatType)) {
                assertGroupMember(userIdStr, toUserId.trim());
            }
        }
        int size = Math.min(Math.max(pageSize, 1), 100);
        int p = Math.max(page, 1);
        int offset = (p - 1) * size;
        java.time.LocalDateTime start = startTime != null && startTime > 0
                ? java.time.Instant.ofEpochMilli(startTime).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
                : null;
        java.time.LocalDateTime end = endTime != null && endTime > 0
                ? java.time.Instant.ofEpochMilli(endTime).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
                : null;
        String kw = keyword.trim();
        long total = messageRepository.countSearch(userIdStr, sessionId, kw, fromUserId, start, end);
        List<ImMessage> found = total > 0
                ? messageRepository.search(userIdStr, sessionId, kw, fromUserId, start, end, size, offset)
                : List.of();
        List<MessageDTO> results = found.stream().map(m -> toMessageDTO(m, userIdStr)).toList();
        recordSearchHistory(userIdStr, kw);
        return MessageSearchPageDTO.builder()
                .keyword(kw)
                .totalCount(total)
                .page(p)
                .pageSize(size)
                .results(results)
                .build();
    }

    @Override
    public List<String> getSearchHistory(int limit) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return List.of();
        }
        int size = Math.min(Math.max(limit, 1), 50);
        List<ImMessageSearchHistory> rows = searchHistoryMapper.selectByUserId(String.valueOf(userId), size);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        return rows.stream().map(ImMessageSearchHistory::getKeyword).filter(k -> k != null && !k.isBlank()).toList();
    }

    @Override
    public List<String> suggestSearchKeywords(String prefix, int limit) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return List.of();
        }
        int size = Math.min(Math.max(limit, 1), 20);
        String p = prefix == null ? "" : prefix.trim();
        List<String> list = searchHistoryMapper.suggestKeywords(String.valueOf(userId), p, size);
        return list != null ? list : List.of();
    }

    @Override
    public void clearSearchHistory() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return;
        }
        searchHistoryMapper.deleteByUserId(String.valueOf(userId));
    }

    /**
     * 「提及我的消息」分页。
     * 消息本体复用 {@link #toMessageDTO}，不在提及服务里再拼一套渲染口径。
     */
    @Override
    public MessageMentionPageDTO listMentions(boolean onlyUnread, int page, int pageSize) {
        Long current = getCurrentUserId();
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 100);
        if (current == null) {
            return emptyMentionPage(safePage, safeSize, onlyUnread);
        }
        String userIdStr = String.valueOf(current);
        long total = mentionService.countMentions(userIdStr, onlyUnread);
        if (total <= 0) {
            return emptyMentionPage(safePage, safeSize, onlyUnread);
        }
        List<ImMessageMention> rows =
                mentionService.queryMentions(userIdStr, onlyUnread, (safePage - 1) * safeSize, safeSize);
        if (rows.isEmpty()) {
            return emptyMentionPage(safePage, safeSize, onlyUnread);
        }
        List<String> msgIds = rows.stream().map(ImMessageMention::getMessageId).distinct().toList();
        Map<String, ImMessage> messageById = new HashMap<>();
        for (ImMessage message : messageRepository.findByIds(msgIds)) {
            messageById.putIfAbsent(message.getId(), message);
        }
        List<MessageMentionPageDTO.MentionItemDTO> items = new ArrayList<>(rows.size());
        for (ImMessageMention row : rows) {
            ImMessage message = messageById.get(row.getMessageId());
            // 消息已删除或不可见：跳过条目但不虚报总数之外的数据，分页偏移仍稳定
            if (message == null) {
                continue;
            }
            items.add(MessageMentionPageDTO.MentionItemDTO.builder()
                    .mentionId(row.getId())
                    .mentionType(row.getMentionType())
                    .readState(row.getIsRead())
                    .mentionTime(row.getCreateTime())
                    .sessionId(row.getSessionId())
                    .groupId(row.getGroupId())
                    .chatType(row.getChatType())
                    .message(toMessageDTO(message, userIdStr))
                    .build());
        }
        return MessageMentionPageDTO.builder()
                .totalCount(total)
                .page(safePage)
                .pageSize(safeSize)
                .onlyUnread(onlyUnread)
                .results(items)
                .build();
    }

    @Override
    public void clearMentionUnread(String toUserId, String type) {
        Long current = getCurrentUserId();
        if (current == null) {
            return;
        }
        String userIdStr = String.valueOf(current);
        String chatType = normalizeChatType(type);
        String sessionId = buildChatSessionId(userIdStr, toUserId, chatType);
        mentionService.clearMentions(userIdStr, sessionId, toUserId, chatType);
    }

    private MessageMentionPageDTO emptyMentionPage(int page, int pageSize, boolean onlyUnread) {
        return MessageMentionPageDTO.builder()
                .totalCount(0)
                .page(page)
                .pageSize(pageSize)
                .onlyUnread(onlyUnread)
                .results(List.of())
                .build();
    }

    private void recordSearchHistory(String userId, String keyword) {
        if (userId == null || keyword == null || keyword.isBlank()) {
            return;
        }
        try {
            String kw = keyword.length() > 200 ? keyword.substring(0, 200) : keyword;
            LocalDateTime now = LocalDateTime.now();
            ImMessageSearchHistory po = searchHistoryMapper.createHistory(UUID.randomUUID().toString().replace("-", ""), userId, kw, 1, now, now);
            searchHistoryMapper.upsert(po);
        } catch (Exception e) {
            log.warn("[Message] 记录搜索历史失败: {}", e.getMessage());
        }
    }

    private String getContentTypeStr(Integer contentType) {
        if (contentType == null) return "TEXT";
        return switch (contentType) {
            case 0 -> "TEXT";
            case 1 -> "IMAGE";
            case 2 -> "FILE";
            case 3 -> "VOICE";
            case 4 -> "VIDEO";
            case 5 -> "MERGE_FORWARD";
            case 6 -> "LOCATION";
            default -> "TEXT";
        };
    }

    private Integer parseContentType(String contentType) {
        if (contentType == null) return null;
        return switch (contentType.toUpperCase()) {
            case "IMAGE" -> 1;
            case "FILE" -> 2;
            case "VOICE" -> 3;
            case "VIDEO" -> 4;
            case "MERGE_FORWARD" -> 5;
            case "LOCATION" -> 6;
            default -> 0;
        };
    }

    /**
     * 统一附件规范：媒体 URL 保持相对路径（如 /im/yyyy-MM/xxx），禁止再拼 /api。
     * <p>历史脏数据可能已带 /api/im/... 前缀，这里剥掉错误前缀，避免前端走 /api 代理后
     * 后端按静态资源查找 api/im/... 导致空气泡 / 下载到 JSON 错误体。</p>
     */
    private String normalizeMediaUrl(String content) {
        if (content == null || content.isBlank()) return null;
        String value = content.trim();
        if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:") || value.startsWith("blob:")) {
            return value;
        }
        if (value.startsWith("/api/")) {
            value = value.substring(4);
        } else if ("/api".equals(value)) {
            return null;
        }
        if (!value.startsWith("/")) {
            value = "/" + value;
        }
        return value;
    }

    /** ，统一后端权威 fileSize 返回 */
    private String mergeExtData(SendMessageCommand command) {
        JSONObject extDataJson = parseExtData(command.extendData());
        if (command.fileName() != null && !command.fileName().isBlank()) {
            extDataJson.put("fileName", command.fileName());
        }
        if (command.fileUrl() != null && !command.fileUrl().isBlank()) {
            extDataJson.put("fileUrl", command.fileUrl());
        }
        if (command.fileSize() != null && command.fileSize() >= 0) {
            extDataJson.put("fileSize", command.fileSize());
        }
        Integer duration = resolveCommandDuration(command);
        if (duration != null && duration > 0) {
            extDataJson.put("duration", duration);
        }
        // P1-4：位置消息把坐标快照写入 ext_data（content 仍存完整 JSON）
        String type = command.contentType() != null ? command.contentType().toUpperCase() : "";
        if ("LOCATION".equals(type) && command.content() != null && !command.content().isBlank()) {
            try {
                JSONObject loc = JSONObject.parseObject(command.content().trim());
                if (loc != null) {
                    if (loc.get("lat") != null) extDataJson.put("lat", loc.get("lat"));
                    if (loc.get("lng") != null) extDataJson.put("lng", loc.get("lng"));
                    if (loc.getString("name") != null) extDataJson.put("locationName", loc.getString("name"));
                    if (loc.getString("address") != null) extDataJson.put("address", loc.getString("address"));
                }
            } catch (Exception ignored) {
                /* content 非 JSON 时忽略 */
            }
        }
        mergeReplyInfo(command, extDataJson);
        return extDataJson.isEmpty() ? null : extDataJson.toJSONString();
    }

    // 确认使用fastjson2，修复SEC-C5反序列化漏洞
    private void mergeReplyInfo(SendMessageCommand command, JSONObject extDataJson) {
        Object rawReplyInfo = command.replyInfo();
        JSONObject replyInfoJson = null;
        if (rawReplyInfo instanceof JSONObject jsonObject) {
            replyInfoJson = jsonObject;
        } else if (rawReplyInfo instanceof String raw && !raw.isBlank()) {
            try {
                replyInfoJson = JSONObject.parseObject(raw);
            } catch (Exception ignored) {
                replyInfoJson = null;
            }
        } else if (rawReplyInfo instanceof java.util.Map<?, ?> map) {
            try {
                replyInfoJson = new JSONObject(new LinkedHashMap<>(map));
            } catch (Exception ignored) {
                replyInfoJson = null;
            }
        }

        if (replyInfoJson == null) {
            String replyMsgId = resolveReplyMsgId(command);
            String replyContent = resolveReplyContent(command);
            if ((replyMsgId == null || replyMsgId.isBlank()) && (replyContent == null || replyContent.isBlank())) {
                return;
            }
            replyInfoJson = new JSONObject(new LinkedHashMap<>());
            if (replyMsgId != null && !replyMsgId.isBlank()) {
                replyInfoJson.put("msgId", replyMsgId);
            }
            if (replyContent != null && !replyContent.isBlank()) {
                replyInfoJson.put("content", replyContent);
            }
            replyInfoJson.put("contentType", "TEXT");
        }

        extDataJson.put("replyInfo", replyInfoJson);
    }

    /** 从 replyMsgId / 旧 replyCid / replyInfo.msgId 解析引用消息 ID */
    private String resolveReplyMsgId(SendMessageCommand command) {
        String direct = firstNonBlank(command.replyMsgId(), command.replyCid());
        if (direct != null && !direct.isBlank()) {
            return direct;
        }
        Object raw = command.replyInfo();
        if (raw instanceof java.util.Map<?, ?> map) {
            Object msgId = map.get("msgId");
            if (msgId == null) msgId = map.get("cid");
            if (msgId != null && !String.valueOf(msgId).isBlank()) {
                return String.valueOf(msgId).trim();
            }
        } else if (raw instanceof JSONObject json) {
            String msgId = firstNonBlank(json.getString("msgId"), json.getString("cid"));
            if (msgId != null && !msgId.isBlank()) {
                return msgId;
            }
        }
        return null;
    }

    private String resolveReplyContent(SendMessageCommand command) {
        String direct = command.replyContent();
        if (direct != null && !direct.isBlank()) {
            return direct;
        }
        Object raw = command.replyInfo();
        if (raw instanceof java.util.Map<?, ?> map) {
            Object content = map.get("content");
            if (content != null && !String.valueOf(content).isBlank()) {
                return String.valueOf(content).trim();
            }
        } else if (raw instanceof JSONObject json) {
            String content = json.getString("content");
            if (content != null && !content.isBlank()) {
                return content;
            }
        }
        return null;
    }

    // 确认使用fastjson2，修复SEC-C5反序列化漏洞
    /** ，兼容历史非JSON格式 */
    private JSONObject parseExtData(String extData) {
        if (extData == null || extData.isBlank()) {
            return new JSONObject();
        }
        try {
            return JSONObject.parseObject(extData);
        } catch (Exception ignored) {
            return new JSONObject();
        }
    }

    /**  */
    private String resolveFileName(ImMessage message, String content, JSONObject extDataJson) {
        if (message.getFileName() != null && !message.getFileName().isBlank()) {
            return message.getFileName();
        }
        String extName = extDataJson.getString("fileName");
        if (extName != null && !extName.isBlank()) {
            return extName;
        }
        if (content == null || content.isBlank()) {
            return null;
        }
        int slash = content.lastIndexOf('/');
        return slash >= 0 ? content.substring(slash + 1) : content;
    }

    /**  */
    private Long resolveFileSize(ImMessage message, JSONObject extDataJson) {
        if (message.getFileSize() != null && message.getFileSize() >= 0) {
            return message.getFileSize();
        }
        Long extSize = extDataJson.getLong("fileSize");
        if (extSize != null && extSize >= 0) {
            return extSize;
        }
        return null;
    }

    /**
     * P1-2：媒体消息落库 content 优先用 fileUrl；兼容旧客户端把语音时长塞进 content。
     */
    private String resolvePersistedContent(SendMessageCommand command) {
        String content = command.content();
        String fileUrl = command.fileUrl();
        String type = command.contentType() != null ? command.contentType().toUpperCase() : "TEXT";
        boolean media = "VOICE".equals(type) || "IMAGE".equals(type) || "VIDEO".equals(type) || "FILE".equals(type);
        if (media && fileUrl != null && !fileUrl.isBlank()) {
            if (content == null || content.isBlank() || looksLikeDurationOnly(content)) {
                return fileUrl.trim();
            }
        }
        return content;
    }

    private Integer resolveCommandDuration(SendMessageCommand command) {
        if (command.duration() != null && command.duration() > 0) {
            return command.duration();
        }
        JSONObject ext = parseExtData(command.extendData());
        Integer fromExt = ext.getInteger("duration");
        if (fromExt != null && fromExt > 0) {
            return fromExt;
        }
        String type = command.contentType() != null ? command.contentType().toUpperCase() : "";
        if ("VOICE".equals(type) && looksLikeDurationOnly(command.content())) {
            try {
                return (int) Math.round(Double.parseDouble(command.content().trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String resolveMediaFileUrl(ImMessage message, String content, String contentType, JSONObject extDataJson) {
        String fromDomain = message.getFileUrl();
        String fromExt = extDataJson != null ? extDataJson.getString("fileUrl") : null;
        // 优先真实 URL；避免历史「content=时长」被当成媒体地址
        for (String candidate : new String[]{fromDomain, fromExt, content}) {
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            if ("VOICE".equals(contentType) && looksLikeDurationOnly(candidate)) {
                continue;
            }
            return normalizeMediaUrl(candidate);
        }
        return null;
    }

    private Integer resolveDuration(ImMessage message, String contentType, String rawContent, JSONObject extDataJson) {
        if (message.getDuration() != null && message.getDuration() > 0) {
            return message.getDuration();
        }
        Integer fromExt = extDataJson != null ? extDataJson.getInteger("duration") : null;
        if (fromExt != null && fromExt > 0) {
            return fromExt;
        }
        if ("VOICE".equals(contentType) && looksLikeDurationOnly(rawContent)) {
            try {
                return (int) Math.round(Double.parseDouble(rawContent.trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    /** 旧客户端把语音时长（秒）写在 content，形如 "3" / "12.5" */
    static boolean looksLikeDurationOnly(String value) {
        if (value == null) {
            return false;
        }
        String t = value.trim();
        return t.matches("\\d{1,4}(\\.\\d+)?");
    }
}
