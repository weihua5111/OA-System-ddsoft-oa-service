package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.MessageSearchPageDTO;
import org.flowengine.application.im.dto.SendMessageCommand;

import java.util.List;
import java.util.Map;

/**
 * 消息应用服务接口（DDD Application 层）
 * 封装消息相关业务逻辑：发送消息、获取历史、已读、撤回等
 *
 */
public interface ImMessageApplicationService {

    MessageDTO sendMessage(SendMessageCommand command);

    /**
     * 服务端代发好友文本消息（不依赖登录上下文，发送人由参数指定）。
     * <p>
     * {@link #sendMessage} 从 Sa-Token 取当前登录用户作发送人，异步线程/系统账号场景不可用；
     * 本方法供「助手」等系统账号给指定用户发通知类好友消息，复用同一套
     * 落库 + 会话维护 + 缓存失效 + 事务提交后实时推送 链路，保证 IM 会话列表/未读/历史一致。
     * 独立事务（REQUIRES_NEW）：发送失败只回滚本条消息，不污染调用方事务。
     *
     * @param fromUserId   发送人 userId（系统账号，如助手）
     * @param fromUsername 发送人显示名
     * @param toUserId     接收人 userId
     * @param content      文本内容
     * @return 消息 DTO
     */
    MessageDTO sendServerFriendMessage(String fromUserId, String fromUsername, String toUserId, String content);

    List<MessageDTO> getChatHistory(String toUserId, String type, String msgId, Integer limit);

    /**
     * 获取聊天记录（支持方向）
     * @param direction before=更早历史（默认）；after=缺口补拉（msgId 之后）
     */
    List<MessageDTO> getChatHistory(String toUserId, String type, String msgId, Integer limit, String direction);

    List<MessageDTO> getUserChatlog(String id, String type, String stateDate, String endDate, Integer limit);

    void markAsRead(String fromUserId, String type);

    /**
     * 指定读者用户的已读重载（供 /fa 兼容层委托调用）。
     * <p>
     * 2 参版本从 Sa-Token 上下文取当前登录用户，PC 主链路可用；
     * appfa-compat 的上下文口径不同，必须显式传入读者 ID 才能复用同一套
     * 「消息置读 → 回执落库 → 双通道推送」逻辑，避免两套已读实现漂移。
     *
     * @param readerUserId 执行已读的用户 ID（读者）
     * @param fromUserId   会话对端：私聊=对方 userId，群聊=groupId（与 2 参版本口径一致）
     * @param type         friend / group
     */
    void markAsRead(String readerUserId, String fromUserId, String type);

    /**
     * 20261204-chenweihua：可视即已读。
     * <p>
     * 前端只在消息真正出现在聊天可视区域时才上报它的 msgId，后端按 msgId 精确置读，
     * 不再「打开会话就算全读」。只有真被置读的行才会写已读记录并推 msg_state。
     *
     * @param fromUserId 会话对端：私聊=对方 userId，群聊=groupId
     * @param type       friend / group
     * @param msgIds     本次真正看到的消息 ID
     * @return 该会话剩余的未读条数（前端据此校准角标；出错时为 0）
     */
    long markMessagesAsRead(String fromUserId, String type, List<String> msgIds);

    void withdrawMessage(String msgId);

    long getUnreadCount();

    List<Map<String, Object>> getMsgReadInfo(String ids);

    void deleteMessage(String msgId);

    MessageDTO getMessageById(String msgId);

    String getRecentlyMsgDate(String id, String type);

    /**
     * 清空会话聊天记录（软删除）
     */
    void clearSessionMessages(String sessionId, String type);

    /**
     * 统一消息确认回执（ACK）
     */
    void ackMessage(String msgId, String userId, String status);

    /**
     * P1-5：关键词搜索消息（会话内或本人参与的全局），含总数并记录搜索历史
     */
    MessageSearchPageDTO searchMessages(String keyword, String toUserId, String type,
                                        String fromUserId, Long startTime, Long endTime,
                                        int page, int pageSize);

    /** P1-5：当前用户搜索历史关键词 */
    List<String> getSearchHistory(int limit);

    /** P1-5：搜索建议（基于历史前缀/热度） */
    List<String> suggestSearchKeywords(String prefix, int limit);

    /** P1-5：清空当前用户搜索历史 */
    void clearSearchHistory();

    /**
     * 「提及我的消息」分页（当前登录用户）。
     *
     * @param onlyUnread true=只看未读提及
     */
    org.flowengine.application.im.dto.MessageMentionPageDTO listMentions(
            boolean onlyUnread, int page, int pageSize);

    /**
     * 清零某会话的「有人@我」。
     *
     * @param toUserId 群聊=groupId，私聊=对端 userId
     * @param type     friend / group
     */
    void clearMentionUnread(String toUserId, String type);
}
