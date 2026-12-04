package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.im.infrastructure.converter.ImMessageAtFieldCodec;
import org.flowengine.im.infrastructure.mapper.ImMessageMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import com.alibaba.fastjson2.JSONObject;

import java.time.Duration;
import java.time.LocalDateTime;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 即时通讯消息仓储实现（DDD Infrastructure 层）
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImMessageRepositoryImpl implements ImMessageRepository {

    private static final String CONV_SEQ_PREFIX = "im:conv:seq:";
    private static final String CONV_SEQ_LOCK_PREFIX = "im:conv:seq:lock:";

    private final ImMessageMapper mapper;

    /** 可选：无 Redis 时回退 DB max+1 */
    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public Optional<ImMessage> findById(String msgId) {
        ImMessagePO po = mapper.selectByMsgId(msgId);
        return Optional.ofNullable(convertToDomain(po));
    }

    @Override
    public List<ImMessage> findByIds(List<String> msgIds) {
        if (msgIds == null || msgIds.isEmpty()) {
            return List.of();
        }
        List<String> validIds = msgIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toList();
        if (validIds.isEmpty()) {
            return List.of();
        }
        List<ImMessagePO> pos = mapper.selectByMsgIds(validIds);
        if (pos == null || pos.isEmpty()) {
            return List.of();
        }
        return pos.stream()
                .map(this::convertToDomain)
                .filter(Objects::nonNull)
                .toList();
    }

    private ImMessage convertToDomain(ImMessagePO po) {
        if (po == null) return null;
        ImMessage msg = new ImMessage();
        msg.setId(po.getId());
        msg.setSessionId(po.getSessionId());
        // P1-10新增：映射clientMsgId
        msg.setClientMsgId(po.getClientMsgId());
        // P2-17新增：映射conversationSeq
        msg.setConversationSeq(po.getConversationSeq());
        // 数据库保存的是系统内部数字用户 ID，领域层统一使用字符串 ID。
        msg.setFromUserId(po.getFromUserId() != null ? String.valueOf(po.getFromUserId()) : null);
        msg.setFromUsername(po.getFromUserName());
        msg.setToUserId(po.getToUserId() != null ? String.valueOf(po.getToUserId()) : null);
        msg.setToUsername(po.getToUserName());
        // chat_type from DB is String ("friend" or "group"), convert to Integer for domain
        if (po.getChatType() != null) {
            msg.setChatType("group".equals(po.getChatType()) ? 1 : 0);
        }
        msg.setMsgType(po.getMessageType());
        msg.setContent(po.getContent());
        msg.setFileName(extractFileName(po));
        msg.setFileUrl(extractFileUrl(po));
        msg.setFileSize(extractFileSize(po));
        msg.setDuration(extractDuration(po));
        // content_type from DB is String, convert to Integer for domain
        if (po.getContentType() != null) {
            try {
                msg.setContentType(Integer.parseInt(po.getContentType()));
            } catch (NumberFormatException e) {
                msg.setContentType(0); // default to text
            }
        }
        msg.setExtendData(po.getExtData());
        msg.setRecallDays(po.getRecallDays());
        msg.setCreateTime(po.getSendTime());
        // 映射 is_read（PO 字段名是 readStatus，见 ImMessageMapper.xml 的 result 映射）。
        // 之前没映射，前端拿到的 readState 永远是 null，已读/未读只能靠猜。
        msg.setReadState(parseReadState(po.getReadStatus()));
        // P0-1新增：映射撤回相关字段
        msg.setWithdrawTime(po.getWithdrawTime());
        msg.setWithdrawUserId(po.getWithdrawUserId());
        msg.setWithdrawReason(po.getWithdrawReason());
        // P0-1新增：映射已读统计字段
        msg.setReadCount(po.getReadCount());
        msg.setReadUserIds(po.getReadUserIds());
        msg.setLastReadTime(po.getLastReadTime());
        // @提及两列回读
        msg.setAtUserIds(ImMessageAtFieldCodec.splitAtUserIds(po.getAtUserIds()));
        msg.setAtAll(ImMessageAtFieldCodec.toAtAllFlag(po.getAtAll()));
        return msg;
    }

    /** is_read 在库里是 '0'/'1' 字符，转成领域层的 0/1 整数；缺失或非法值按未读处理。 */
    private Integer parseReadState(String readStatus) {
        if (readStatus == null || readStatus.isBlank()) return 0;
        return "1".equals(readStatus.trim()) ? 1 : 0;
    }

    @Override
    public List<ImMessage> findHistory(String userId, String toUserId, String chatType, String beforeMsgId, int limit) {
        String sessionId = resolveSessionId(userId, toUserId, chatType);
        List<ImMessagePO> list;
        if (beforeMsgId != null && !beforeMsgId.isEmpty()) {
            list = mapper.selectHistory(sessionId, beforeMsgId, limit, userId);
        } else {
            list = mapper.selectBySessionId(sessionId, limit, userId);
        }
        // 旧数据可能没有按新 session_id 规则落库；双方都是系统数字 ID 时，按 from/to 参与人再兜底查一次。
        if (list.isEmpty() && !isGroupChat(chatType) && isNumeric(userId) && isNumeric(toUserId)) {
            list = mapper.selectByParticipants(Long.parseLong(userId), Long.parseLong(toUserId), limit, userId);
        }
        log.info("[IM-Trace] 按sessionId查询历史消息: userId={}, requestId={}, chatType={}, sessionId={}, beforeMsgId={}, limit={}, count={}",
            userId, toUserId, chatType, sessionId, beforeMsgId, limit, list.size());
        return list.stream().map(this::convertToDomain).toList();
    }

    @Override
    public List<ImMessage> findHistoryAfter(String userId, String toUserId, String chatType, String afterMsgId, int limit) {
        if (afterMsgId == null || afterMsgId.isBlank()) {
            return findHistory(userId, toUserId, chatType, null, limit);
        }
        String sessionId = resolveSessionId(userId, toUserId, chatType);
        List<ImMessagePO> list = mapper.selectHistoryAfter(sessionId, afterMsgId, limit, userId);
        log.info("[IM-Trace] 缺口补拉: userId={}, requestId={}, chatType={}, sessionId={}, afterMsgId={}, limit={}, count={}",
            userId, toUserId, chatType, sessionId, afterMsgId, limit, list.size());
        return list.stream().map(this::convertToDomain).toList();
    }

    /**
     * 解析历史消息查询使用的 session_id。
     * 前端已统一传 sessionId；兼容旧调用，当 requestId 不是 sessionId 时再按双方 ID 计算。
     */
    private String resolveSessionId(String userId, String requestId, String chatType) {
        if (requestId == null || requestId.isBlank()) return null;
        // 群：session_id=groupId（成员校验在应用层）
        if (isGroupChat(chatType)) return requestId;
        // 私聊：形如 a_b 的 sessionId 必须包含当前用户，否则按「对方 userId」重新推导，避免越权读他人会话
        if (requestId.contains("_")) {
            int sep = requestId.indexOf('_');
            String left = requestId.substring(0, sep);
            String right = requestId.substring(sep + 1);
            if (userId != null && (userId.equals(left) || userId.equals(right))) {
                return requestId;
            }
            log.warn("[IM] 拒绝非本人 sessionId 直通: userId={}, requestId={}", userId, requestId);
            if (userId == null || userId.isEmpty()) return null;
            return compareUserId(userId, requestId) <= 0 ? userId + "_" + requestId : requestId + "_" + userId;
        }
        if (userId == null || userId.isEmpty()) return requestId;
        return compareUserId(userId, requestId) <= 0 ? userId + "_" + requestId : requestId + "_" + userId;
    }

    /**
     * 兼容数字 ID 与 UUID/字符串 ID 的会话排序。
     * <p>
     * 历史消息查询的 sessionId 必须与保存消息时的生成规则一致，不能直接 Long.parseLong，
     * 否则企业微信/旧 IM 迁移过来的 32 位字符串用户 ID 会触发 NumberFormatException。
     */
    private int compareUserId(String userId, String toUserId) {
        if (isNumeric(userId) && isNumeric(toUserId)) {
            return new BigInteger(userId).compareTo(new BigInteger(toUserId));
        }
        return userId.compareTo(toUserId);
    }

    private boolean isNumeric(String value) {
        return value != null && value.matches("\\d+");
    }

    /** 统一识别群聊类型，避免 groupchat 与 group 分支不一致导致 session_id 计算错误。 */
    private boolean isGroupChat(String chatType) {
        return "group".equals(chatType) || "groupchat".equals(chatType);
    }

    /** 将系统内部数字 ID 转为 Long，外部字符串 ID 返回 null，由 session_id 承载会话关系。 */
    private Long toLongOrNull(String value) {
        return isNumeric(value) ? Long.parseLong(value) : null;
    }

    @Override
    public List<ImMessage> findUnreadByUserId(String userId) {
        // bigint 列只能绑数值参数，见 ImMessageMapper#selectUnreadByUserId 注释
        return mapper.selectUnreadByUserId(toLongOrNull(userId), 100, userId).stream()
            .map(this::convertToDomain)
            .toList();
    }

    @Override
    public ImMessage save(ImMessage message) {
        ImMessagePO po = new ImMessagePO();
        po.setId(message.getId());
        po.setSessionId(message.getSessionId());
        // P1-10新增：映射clientMsgId
        po.setClientMsgId(message.getClientMsgId());
        // P2-17新增：映射conversationSeq
        po.setConversationSeq(message.getConversationSeq());
        // 数据库 from_user_id/to_user_id 当前仍是 bigint，非数字外部 ID 不写入这两个列，避免 PostgreSQL 类型错误。
        po.setFromUserId(toLongOrNull(message.getFromUserId()));
        po.setFromUserName(message.getFromUsername());
        po.setToUserId(toLongOrNull(message.getToUserId()));
        po.setToUserName(message.getToUsername());
        // chatType is Integer in domain, convert to String for DB
        po.setChatType(message.getChatType() != null && message.getChatType() == 1 ? "group" : "friend");
        po.setMessageType(message.getMsgType());
        po.setContent(message.getContent());
        // contentType is Integer in domain, convert to String for DB
        po.setContentType(message.getContentType() != null ? String.valueOf(message.getContentType()) : "0");
        po.setExtData(mergeExtData(message));
        po.setRecallDays(message.getRecallDays());
        po.setSendTime(message.getCreateTime());
        po.setCreateBy(message.getCreateBy());
        po.setCreateTime(message.getCreateTime() != null ? message.getCreateTime() : LocalDateTime.now());
        // P0-1新增：映射撤回相关字段
        po.setWithdrawTime(message.getWithdrawTime());
        po.setWithdrawUserId(toLongOrNull(String.valueOf(message.getWithdrawUserId())));
        po.setWithdrawReason(message.getWithdrawReason());
        // P0-1新增：映射已读统计字段
        po.setReadCount(message.getReadCount());
        po.setReadUserIds(message.getReadUserIds());
        po.setLastReadTime(message.getLastReadTime());
        // @提及两列（逗号串 ↔ List），明细行由 ImMessageMentionService 落
        po.setAtUserIds(ImMessageAtFieldCodec.joinAtUserIds(message.getAtUserIds()));
        po.setAtAll(ImMessageAtFieldCodec.toAtAllColumn(message.isAtAll()));
        mapper.insert(po);
        return message;
    }

    @Override
    public org.flowengine.domain.model.im.aggregate.Message save(org.flowengine.domain.model.im.aggregate.Message message) {
        ImMessagePO po = new ImMessagePO();
        po.setId(message.getId());
        po.setSessionId(message.getSessionId());
        // P1-10新增：映射clientMsgId
        po.setClientMsgId(message.getClientMsgId());
        // P2-17新增：映射conversationSeq（Message类型暂不支持，留空）
        po.setConversationSeq(null);
        // 数据库 from_user_id/to_user_id 当前仍是 bigint，非数字外部 ID 不写入这两个列，避免 PostgreSQL 类型错误。
        po.setFromUserId(toLongOrNull(message.getFromUserId()));
        po.setToUserId(toLongOrNull(message.getToId()));
        po.setMessageType(message.getMessageType());
        po.setContent(message.getContent());
        if (message.getContentFormat() != null) {
            po.setContentType("1");
        }
        po.setSendTime(message.getSendTime());
        po.setCreateTime(message.getSendTime() != null ? message.getSendTime() : LocalDateTime.now());
        po.setCreateBy(message.getCreateBy());
        // P0-1新增：映射撤回相关字段（Message类型暂不支持，留空）
        po.setWithdrawTime(null);
        po.setWithdrawUserId(null);
        po.setWithdrawReason(null);
        // P0-1新增：映射已读统计字段（Message类型暂不支持，留空）
        po.setReadCount(0);
        po.setReadUserIds("[]");
        po.setLastReadTime(null);
        // @提及（Message 类型不承载提及，显式置空避免落库为 unknown 状态）
        po.setAtUserIds(null);
        po.setAtAll(0);
        mapper.insert(po);
        return message;
    }

    @Override
    public Optional<ImMessage> findByClientMsgId(String clientMsgId) {
        if (clientMsgId == null || clientMsgId.isBlank()) {
            return Optional.empty();
        }
        ImMessagePO po = mapper.selectByClientMsgId(clientMsgId);
        return Optional.ofNullable(convertToDomain(po));
    }

    @Override
    public void updateReadState(String toUserId, String fromId) {
        mapper.updateReadState(toLongOrNull(toUserId), toLongOrNull(fromId));
    }

    @Override
    public void withdraw(String msgId) {
        mapper.withdraw(msgId);
    }

    @Override
    public long countUnread(String userId) {
        // bigint 列只能绑数值参数：原来按 String 绑定，PG 直接报类型不匹配，
        // /fe/im/message/unread 整条 500，未读徽标永远拿不到数（viewerId 走 varchar 列，保持 String）
        return mapper.countUnread(toLongOrNull(userId), userId);
    }

    @Override
    public List<ImMessage> findUnreadMessages(String userId) {
        return findUnreadByUserId(userId);
    }

    @Override
    public List<ImMessage> findBySessionId(String sessionId, String chatType) {
        // 无查看者的内部聚合查询（已读回执等），不带按用户清空的水印：viewerId 传 null 即不做过滤
        return mapper.selectBySessionId(sessionId, 50, null).stream()
            .map(this::convertToDomain)
            .toList();
    }

    @Override
    public Optional<org.flowengine.domain.model.im.aggregate.Message> findByMsgId(String msgId) {
        return Optional.empty();
    }

    @Override
    public List<org.flowengine.domain.model.im.aggregate.Message> findBySessionId(String sessionId, int pageNum, int pageSize) {
        return List.of();
    }

    @Override
    public List<org.flowengine.domain.model.im.aggregate.Message> findBySessionIdBefore(String sessionId, String beforeMessageId, int limit) {
        return List.of();
    }

    @Override
    public void deleteById(String msgId) {
        mapper.deleteById(msgId);
    }

    @Override
    public void markAsRead(String messageId) {
        mapper.markAsRead(messageId);
    }

    @Override
    public void markSessionAsRead(String sessionId, Long userId, String chatType) {
        mapper.markSessionAsRead(sessionId, userId, chatType != null ? chatType : "friend");
    }

    /**
     * 20261204-chenweihua：按 msgId 精确标记已读（可视即已读）。
     * 空集合直接返回 0，避免拼出 `IN ()` 这种非法 SQL。
     */
    @Override
    public int markMessagesAsRead(String sessionId, Long userId, String chatType, java.util.List<String> msgIds) {
        if (sessionId == null || sessionId.isBlank() || userId == null || msgIds == null || msgIds.isEmpty()) {
            return 0;
        }
        return mapper.markMessagesAsRead(sessionId, userId, chatType != null ? chatType : "friend", msgIds);
    }

    @Override
    public long countUnreadInSession(String sessionId, Long userId, String viewerId, String chatType) {
        if (sessionId == null || sessionId.isBlank() || userId == null) {
            return 0L;
        }
        return mapper.countUnreadInSession(sessionId, userId, viewerId, chatType != null ? chatType : "friend");
    }

    @Override
    public Long getNextConversationSeq(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return 1L;
        }
        if (stringRedisTemplate != null) {
            try {
                seedConversationSeqIfNeeded(sessionId);
                Long next = stringRedisTemplate.opsForValue().increment(CONV_SEQ_PREFIX + sessionId);
                if (next != null && next > 0) {
                    return next;
                }
            } catch (Exception e) {
                log.warn("[IM-Seq] Redis 取号失败，回退 DB: sessionId={}, err={}", sessionId, e.getMessage());
            }
        }
        return nextSeqFromDb(sessionId);
    }

    /** 首次取号前将 Redis 种子设为 DB max，避免冷启动从 1 与历史冲突 */
    private void seedConversationSeqIfNeeded(String sessionId) {
        String key = CONV_SEQ_PREFIX + sessionId;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
            return;
        }
        String lockKey = CONV_SEQ_LOCK_PREFIX + sessionId;
        Boolean locked = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, "1", Duration.ofSeconds(10));
        try {
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                return;
            }
            if (!Boolean.TRUE.equals(locked)) {
                // 他机正在初始化：短暂等待 key 出现
                for (int i = 0; i < 20; i++) {
                    try {
                        Thread.sleep(25L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                        return;
                    }
                }
            }
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                return;
            }
            Long maxSeq = mapper.selectMaxConversationSeq(sessionId);
            long seed = maxSeq == null ? 0L : maxSeq;
            stringRedisTemplate.opsForValue().setIfAbsent(key, String.valueOf(seed));
        } finally {
            if (Boolean.TRUE.equals(locked)) {
                stringRedisTemplate.delete(lockKey);
            }
        }
    }

    /** 无 Redis 或异常时的尽力取号（非绝对原子） */
    private Long nextSeqFromDb(String sessionId) {
        Long maxSeq = mapper.selectMaxConversationSeq(sessionId);
        return maxSeq == null ? 1L : maxSeq + 1;
    }

    @Override
    public List<Long> detectSequenceGaps(String sessionId, Long lastReceivedSeq) {
        // Sprint C：检测序列缺口
        List<Long> seqAfter = mapper.selectSeqAfter(sessionId, lastReceivedSeq);
        if (seqAfter.isEmpty()) {
            return Collections.emptyList();
        }
        
        // 检测连续性缺口
        List<Long> gaps = new ArrayList<>();
        long expectedSeq = lastReceivedSeq + 1;
        
        for (Long actualSeq : seqAfter) {
            if (actualSeq > expectedSeq) {
                // 发现缺口：expectedSeq 到 actualSeq-1 之间的序列号缺失
                for (long missingSeq = expectedSeq; missingSeq < actualSeq; missingSeq++) {
                    gaps.add(missingSeq);
                }
            }
            expectedSeq = actualSeq + 1;
        }
        
        return gaps;
    }

    @Override
    public List<ImMessage> findBySequenceRange(String sessionId, Long startSeq, Long endSeq) {
        // Sprint C：根据序列号范围查询消息
        List<ImMessagePO> pos = mapper.selectBySequenceRange(sessionId, startSeq, endSeq);
        List<ImMessage> result = new ArrayList<>();
        for (ImMessagePO po : pos) {
            result.add(convertToDomain(po));
        }
        return result;
    }

    @Override
    public void update(ImMessage message) {
        // P0-1新增：更新消息 - 只更新新增的字段
        ImMessagePO po = new ImMessagePO();
        po.setId(message.getId());
        // P0-1新增：映射撤回相关字段
        po.setWithdrawTime(message.getWithdrawTime());
        po.setWithdrawUserId(message.getWithdrawUserId());
        po.setWithdrawReason(message.getWithdrawReason());
        // P0-1新增：映射已读统计字段
        po.setReadCount(message.getReadCount());
        po.setReadUserIds(message.getReadUserIds());
        po.setLastReadTime(message.getLastReadTime());
        // updateSelective（XML 定义），避免与 BaseMapper.updateById
        // 同名冲突导致 Parameter 'readStatus' not found
        mapper.updateSelective(po);
    }

    @Override
    public List<ImMessage> findBySessionId(String sessionId) {
        // P0-1新增：根据会话ID查询所有消息
        List<ImMessagePO> pos = mapper.selectBySessionIdAll(sessionId);
        List<ImMessage> result = new ArrayList<>();
        for (ImMessagePO po : pos) {
            result.add(convertToDomain(po));
        }
        return result;
    }

    @Override
    public List<ImMessage> findFileMessagesBySessionId(String sessionId) {
        // 只取附件消息，供群文件历史回填；SQL 侧按 content_type 过滤并走索引
        List<ImMessagePO> pos = mapper.selectFileMessagesBySessionId(sessionId);
        List<ImMessage> result = new ArrayList<>(pos.size());
        for (ImMessagePO po : pos) {
            ImMessage msg = convertToDomain(po);
            // 群会话没有 file_url 列的独立字段时，地址在 ext_data 中；统一在领域层转换后再使用
            if (msg != null && msg.getFileUrl() != null && !msg.getFileUrl().isBlank()) {
                result.add(msg);
            }
        }
        return result;
    }

    @Override
    public List<ImMessage> findFileMessagesBySessionIdPage(String sessionId, String keyword, int offset, int limit) {
        // 未绑定群文件夹的群，直接用聊天记录里的附件充当群文件
        List<ImMessagePO> pos = mapper.selectFileMessagesBySessionIdPage(sessionId, keyword, offset, limit);
        List<ImMessage> result = new ArrayList<>(pos.size());
        for (ImMessagePO po : pos) {
            ImMessage msg = convertToDomain(po);
            // 只保留真正带附件地址的记录，过滤 ext_data 形态异常的脏数据
            if (msg != null && msg.getFileUrl() != null && !msg.getFileUrl().isBlank()) {
                result.add(msg);
            }
        }
        return result;
    }

    @Override
    public long countFileMessagesBySessionId(String sessionId, String keyword) {
        return mapper.countFileMessagesBySessionId(sessionId, keyword);
    }

    @Override
    public List<ImMessage> findBeforeTime(LocalDateTime cutoffTime) {
        // P0-1新增：查询指定时间之前的消息
        List<ImMessagePO> pos = mapper.selectBeforeTime(cutoffTime);
        List<ImMessage> result = new ArrayList<>();
        for (ImMessagePO po : pos) {
            result.add(convertToDomain(po));
        }
        return result;
    }

    // 确认使用fastjson2，修复SEC-C5反序列化漏洞
    /** ，兼容空值与脏数据 */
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
    private String extractFileName(ImMessagePO po) {
        JSONObject extDataJson = parseExtData(po.getExtData());
        String fileName = extDataJson.getString("fileName");
        return (fileName == null || fileName.isBlank()) ? null : fileName;
    }

    /**  */
    private String extractFileUrl(ImMessagePO po) {
        JSONObject extDataJson = parseExtData(po.getExtData());
        String fileUrl = extDataJson.getString("fileUrl");
        return (fileUrl == null || fileUrl.isBlank()) ? null : fileUrl;
    }

    /**  */
    private Long extractFileSize(ImMessagePO po) {
        JSONObject extDataJson = parseExtData(po.getExtData());
        Long fileSize = extDataJson.getLong("fileSize");
        return fileSize != null && fileSize >= 0 ? fileSize : null;
    }

    /** P1-2：从扩展字段提取语音/视频时长（秒） */
    private Integer extractDuration(ImMessagePO po) {
        JSONObject extDataJson = parseExtData(po.getExtData());
        Integer duration = extDataJson.getInteger("duration");
        return duration != null && duration > 0 ? duration : null;
    }

    /** ，避免改表前丢失文件大小 */
    private String mergeExtData(ImMessage message) {
        JSONObject extDataJson = parseExtData(message.getExtendData());
        if (message.getFileName() != null && !message.getFileName().isBlank()) {
            extDataJson.put("fileName", message.getFileName());
        }
        if (message.getFileUrl() != null && !message.getFileUrl().isBlank()) {
            extDataJson.put("fileUrl", message.getFileUrl());
        }
        if (message.getFileSize() != null && message.getFileSize() >= 0) {
            extDataJson.put("fileSize", message.getFileSize());
        }
        if (message.getDuration() != null && message.getDuration() > 0) {
            extDataJson.put("duration", message.getDuration());
        }
        return extDataJson.isEmpty() ? null : extDataJson.toJSONString();
    }

    @Override
    public List<ImMessage> search(String userId, String sessionId, String keyword, String fromUserId,
                                  java.time.LocalDateTime startTime, java.time.LocalDateTime endTime,
                                  int limit, int offset) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        int safeOffset = Math.max(offset, 0);
        List<ImMessagePO> list = mapper.selectSearch(
                userId, userId, sessionId, keyword.trim(), fromUserId, startTime, endTime, safeLimit, safeOffset);
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream().map(this::convertToDomain).filter(java.util.Objects::nonNull).toList();
    }

    @Override
    public long countSearch(String userId, String sessionId, String keyword, String fromUserId,
                            java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) {
        if (keyword == null || keyword.isBlank()) {
            return 0L;
        }
        Long n = mapper.countSearch(userId, userId, sessionId, keyword.trim(), fromUserId, startTime, endTime);
        return n == null ? 0L : n;
    }
}
