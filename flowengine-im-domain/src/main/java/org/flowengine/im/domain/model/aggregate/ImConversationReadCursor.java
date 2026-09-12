package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会话读游标聚合根
 * 
 * 用于跟踪用户在每个会话中的阅读位置，支持：
 * - 断点续读：记录用户读到的最新消息序列号
 * - 未读计算：根据游标计算未读消息数量
 * - 多设备同步：各设备共享同一个读游标
 *
 * @author ChenWeihua
 * @date 2026-09-12
 */
public class ImConversationReadCursor implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private Long userId;
    private String sessionId;
    private Long conversationSeq;
    private String msgId;
    private LocalDateTime lastReadTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public ImConversationReadCursor() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    
    public Long getConversationSeq() { return conversationSeq; }
    public void setConversationSeq(Long conversationSeq) { this.conversationSeq = conversationSeq; }
    
    public String getMsgId() { return msgId; }
    public void setMsgId(String msgId) { this.msgId = msgId; }
    
    public LocalDateTime getLastReadTime() { return lastReadTime; }
    public void setLastReadTime(LocalDateTime lastReadTime) { this.lastReadTime = lastReadTime; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
