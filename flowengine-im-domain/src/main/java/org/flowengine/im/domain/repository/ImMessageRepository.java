package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.domain.model.im.aggregate.Message;

import java.util.List;
import java.util.Optional;

/**
 * IM 消息仓储接口（flowengine-im-domain）
 * 定义消息持久化操作，供领域服务使用
 *
 * @author 陈伟华
 */
public interface ImMessageRepository {

    /**
     * 根据消息ID查询
     */
    Optional<ImMessage> findById(String msgId);

    /**
     * 根据消息ID集合批量查询。
     * <p>
     * 供「一次查多条消息」的接口使用（如已读详情），把逐条 findById 的 N 次查询
     * 合并为一次 IN 查询。返回结果不含入参中不存在的ID，调用方需自行按ID索引。
     * </p>
     *
     * @param msgIds 消息ID列表（不可为空元素）
     * @return 命中的消息列表
     */
    List<ImMessage> findByIds(List<String> msgIds);

    /**
     * 根据消息ID查询（返回 Message 类型，用于 application 层）
     */
    Optional<Message> findByMsgId(String msgId);

    /**
     * 查询聊天历史记录
     *
     * @param userId      当前用户ID
     * @param toUserId    对方用户ID或群组ID
     * @param chatType    聊天类型 (friend/group)
     * @param beforeMsgId 分页基准消息ID（查询此消息之前的记录）
     * @param limit       查询数量限制
     * @return 消息列表（按时间倒序）
     */
    List<ImMessage> findHistory(String userId, String toUserId, String chatType, String beforeMsgId, int limit);

    /**
     * 缺口补拉：查询 afterMsgId 之后的新消息（按时间正序）
     */
    List<ImMessage> findHistoryAfter(String userId, String toUserId, String chatType, String afterMsgId, int limit);

    /**
     * 根据会话ID查询消息列表（分页，返回 Message 类型）
     */
    List<Message> findBySessionId(String sessionId, int pageNum, int pageSize);

    /**
     * 根据会话ID查询消息（获取基准消息之前的消息，返回 Message 类型）
     */
    List<Message> findBySessionIdBefore(String sessionId, String beforeMessageId, int limit);

    /**
     * 根据客户端消息ID查询（用于去重 / 幂等命中返回）
     */
    Optional<ImMessage> findByClientMsgId(String clientMsgId);

    /**
     * 查询用户未读消息列表
     */
    List<ImMessage> findUnreadByUserId(String userId);

    /**
     * 保存消息
     */
    ImMessage save(ImMessage message);

    /**
     * 保存消息（返回 Message 类型，用于 application 层）
     */
    Message save(Message message);

    /**
     * 标记消息为已读
     */
    void updateReadState(String toUserId, String fromId);

    /**
     * 标记指定消息已读
     */
    void markAsRead(String messageId);

    /**
     * 标记会话所有消息已读
     */
    void markSessionAsRead(String sessionId, Long userId, String chatType);

    /**
     * 撤回消息
     */
    void withdraw(String msgId);

    /**
     * 删除消息
     */
    void deleteById(String msgId);

    /**
     * 统计用户未读消息数量
     */
    long countUnread(String userId);

    /**
     * 查询用户所有未读消息
     */
    List<ImMessage> findUnreadMessages(String userId);

    /**
     * 根据会话ID查询消息
     */
    List<ImMessage> findBySessionId(String sessionId, String chatType);

    /**
     * P2-17新增：获取会话的下一个序列号
     * @param sessionId 会话ID
     * @return 下一个序列号
     */
    Long getNextConversationSeq(String sessionId);

    /**
     * Sprint C新增：检测会话序列缺口
     * @param sessionId 会话ID
     * @param lastReceivedSeq 最后接收到的序列号
     * @return 缺失的序列号列表（按升序排列）
     */
    List<Long> detectSequenceGaps(String sessionId, Long lastReceivedSeq);

    /**
     * Sprint C新增：根据序列号范围查询消息
     * @param sessionId 会话ID
     * @param startSeq 起始序列号（包含）
     * @param endSeq 结束序列号（包含）
     * @return 消息列表（按序列号升序排列）
     */
    List<ImMessage> findBySequenceRange(String sessionId, Long startSeq, Long endSeq);

    /**
     * P0-1新增：更新消息
     * @param message 消息对象
     */
    void update(ImMessage message);

    /**
     * P0-1新增：根据会话ID查询所有消息
     * @param sessionId 会话ID
     * @return 消息列表
     */
    List<ImMessage> findBySessionId(String sessionId);

    /**
     * 20261109-chenweihua：查询群会话中的图片/视频/文件消息，供「历史群文件回填」使用。
     * <p>群会话的 session_id 就是 groupId；只取带文件地址的附件消息，避免全量加载文本消息。
     *
     * @param sessionId 群会话ID（即群ID）
     * @return 附件消息列表（按发送时间升序）
     */
    List<ImMessage> findFileMessagesBySessionId(String sessionId);

    /**
     * 20261109-chenweihua：分页查询群会话中的附件消息，供「未绑定群文件夹」的群直接展示群文件。
     * <p>翻页在 SQL 侧完成，避免把整个群的历史消息拉进内存。
     *
     * @param sessionId 群会话ID（即群ID）
     * @param keyword   文件名/地址关键字，为空表示不过滤
     * @param offset    偏移量
     * @param limit     每页条数
     * @return 附件消息列表（按发送时间倒序）
     */
    List<ImMessage> findFileMessagesBySessionIdPage(String sessionId, String keyword, int offset, int limit);

    /**
     * 20261109-chenweihua：统计群会话中的附件消息总数（与分页查询同条件）。
     */
    long countFileMessagesBySessionId(String sessionId, String keyword);

    /**
     * P0-1新增：查询指定时间之前的消息
     * @param cutoffTime 截止时间
     * @return 消息列表
     */
    List<ImMessage> findBeforeTime(java.time.LocalDateTime cutoffTime);

    /**
     * P1-5：关键词搜索
     *
     * @param userId     当前用户（全局搜索参与者过滤）
     * @param sessionId  会话 ID；空则全局
     * @param keyword    关键词原文
     * @param fromUserId 可选发送者
     * @param startTime  可选起始
     * @param endTime    可选结束
     * @param limit      条数
     * @param offset     偏移
     */
    List<ImMessage> search(String userId, String sessionId, String keyword, String fromUserId,
                           java.time.LocalDateTime startTime, java.time.LocalDateTime endTime,
                           int limit, int offset);

    /**
     * P1-5：关键词搜索命中总数（与 search 同过滤条件）
     */
    long countSearch(String userId, String sessionId, String keyword, String fromUserId,
                     java.time.LocalDateTime startTime, java.time.LocalDateTime endTime);
}
