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
 * @author 陈伟华
 */
public interface ImMessageApplicationService {

    MessageDTO sendMessage(SendMessageCommand command);

    List<MessageDTO> getChatHistory(String toUserId, String type, String msgId, Integer limit);

    /**
     * 获取聊天记录（支持方向）
     * @param direction before=更早历史（默认）；after=缺口补拉（msgId 之后）
     */
    List<MessageDTO> getChatHistory(String toUserId, String type, String msgId, Integer limit, String direction);

    List<MessageDTO> getUserChatlog(String id, String type, String stateDate, String endDate, Integer limit);

    void markAsRead(String fromUserId, String type);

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
}
