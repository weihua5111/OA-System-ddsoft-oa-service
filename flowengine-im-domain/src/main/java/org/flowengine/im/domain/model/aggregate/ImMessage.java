package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.ChatType;
import org.flowengine.im.domain.model.value.MessageContentType;
import org.flowengine.im.domain.model.value.MsgSourceType;
import org.flowengine.im.domain.model.value.ReadState;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM消息聚合根
 *
 * @author 陈伟华
 */
public class ImMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String sessionId;
    /** P1-10新增：客户端消息ID，用于幂等性校验 */
    private String clientMsgId;
    /** P2-17新增：会话级序列号，用于保证消息顺序和缺口检测 */
    private Long conversationSeq;
    private String fromUserId;
    private String fromUsername;
    private String fromUserAvatar;
    private String toUserId;
    private String toUsername;
    private String toGroupId;
    private Integer chatType;
    private String content;
    private Integer contentType;
    private String msgType;
    private String quoteId;
    private String quoteContent;
    private String extendData;
    private String fileUrl;
    private String fileName;
    private Long fileSize;
    /** 语音/视频时长（秒），持久化在 ext_data.duration */
    private Integer duration;
    private String thumbnailUrl;
    private String locationName;
    private String locationX;
    private String locationY;
    private Integer status;
    /** 已读状态：0=未读，1=已读（20260902-新增，对应 im_message.is_read） */
    private Integer readState;
    /** 撤回时限（秒），默认3天 */
    private Integer recallDays;
    /** P0-1新增：撤回时间 - 消息被撤回的时间戳 */
    private LocalDateTime withdrawTime;
    /** P0-1新增：撤回操作人ID - 执行撤回操作的用户ID */
    private Long withdrawUserId;
    /** P0-1新增：撤回原因 - 撤回时的原因说明（可选） */
    private String withdrawReason;
    /** P0-1新增：已读人数 - 该消息已被多少人已读 */
    private Integer readCount;
    /** P0-1新增：已读用户ID列表 - JSON数组格式，如 "[1,2,3]" */
    private String readUserIds;
    /** P0-1新增：最后已读时间 - 该消息最后一次被已读的时间 */
    private LocalDateTime lastReadTime;
    private LocalDateTime createTime;
    private String createBy;
    private LocalDateTime updateTime;
    private String updateBy;
    /**
     * 20261106-chenweihua：被@用户 ID 列表（仅群聊有值）。
     * 与 im_message.at_user_ids（逗号串）互为映射，明细行在 im_message_mention。
     */
    private java.util.List<String> atUserIds;
    /** 20261106-chenweihua：是否@所有人 */
    private boolean atAll;

    public ImMessage() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    /** P1-10新增：客户端消息ID getter/setter */
    public String getClientMsgId() { return clientMsgId; }
    public void setClientMsgId(String clientMsgId) { this.clientMsgId = clientMsgId; }
    /** P2-17新增：会话级序列号 getter/setter */
    public Long getConversationSeq() { return conversationSeq; }
    public void setConversationSeq(Long conversationSeq) { this.conversationSeq = conversationSeq; }
    public String getFromUserId() { return fromUserId; }
    public void setFromUserId(String fromUserId) { this.fromUserId = fromUserId; }
    public String getFromUsername() { return fromUsername; }
    public void setFromUsername(String fromUsername) { this.fromUsername = fromUsername; }
    public String getFromUserAvatar() { return fromUserAvatar; }
    public void setFromUserAvatar(String fromUserAvatar) { this.fromUserAvatar = fromUserAvatar; }
    public String getToUserId() { return toUserId; }
    public void setToUserId(String toUserId) { this.toUserId = toUserId; }
    public String getToUsername() { return toUsername; }
    public void setToUsername(String toUsername) { this.toUsername = toUsername; }
    public String getToGroupId() { return toGroupId; }
    public void setToGroupId(String toGroupId) { this.toGroupId = toGroupId; }
    public Integer getChatType() { return chatType; }
    public void setChatType(Integer chatType) { this.chatType = chatType; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Integer getContentType() { return contentType; }
    public void setContentType(Integer contentType) { this.contentType = contentType; }
    public String getMsgType() { return msgType; }
    public void setMsgType(String msgType) { this.msgType = msgType; }
    public String getQuoteId() { return quoteId; }
    public void setQuoteId(String quoteId) { this.quoteId = quoteId; }
    public String getQuoteContent() { return quoteContent; }
    public void setQuoteContent(String quoteContent) { this.quoteContent = quoteContent; }
    public String getExtendData() { return extendData; }
    public void setExtendData(String extendData) { this.extendData = extendData; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public Integer getDuration() { return duration; }
    public void setDuration(Integer duration) { this.duration = duration; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }
    public String getLocationX() { return locationX; }
    public void setLocationX(String locationX) { this.locationX = locationX; }
    public String getLocationY() { return locationY; }
    public void setLocationY(String locationY) { this.locationY = locationY; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getRecallDays() { return recallDays != null ? recallDays : 259200; }
    public void setRecallDays(Integer recallDays) { this.recallDays = recallDays; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public java.util.List<String> getAtUserIds() { return atUserIds; }
    public void setAtUserIds(java.util.List<String> atUserIds) { this.atUserIds = atUserIds; }
    public boolean isAtAll() { return atAll; }
    public void setAtAll(boolean atAll) { this.atAll = atAll; }

    /** P0-1新增：撤回时间 getter/setter */
    public LocalDateTime getWithdrawTime() { return withdrawTime; }
    public void setWithdrawTime(LocalDateTime withdrawTime) { this.withdrawTime = withdrawTime; }

    /** P0-1新增：撤回操作人ID getter/setter */
    public Long getWithdrawUserId() { return withdrawUserId; }
    public void setWithdrawUserId(Long withdrawUserId) { this.withdrawUserId = withdrawUserId; }

    /** P0-1新增：撤回原因 getter/setter */
    public String getWithdrawReason() { return withdrawReason; }
    public void setWithdrawReason(String withdrawReason) { this.withdrawReason = withdrawReason; }

    /** P0-1新增：已读人数 getter/setter */
    public Integer getReadCount() { return readCount != null ? readCount : 0; }
    public void setReadCount(Integer readCount) { this.readCount = readCount; }

    /** P0-1新增：已读用户ID列表 getter/setter */
    public String getReadUserIds() { return readUserIds; }
    public void setReadUserIds(String readUserIds) { this.readUserIds = readUserIds; }

    /** P0-1新增：最后已读时间 getter/setter */
    public LocalDateTime getLastReadTime() { return lastReadTime; }
    public void setLastReadTime(LocalDateTime lastReadTime) { this.lastReadTime = lastReadTime; }

    public String getMsgId() { return id; }
    public void setMsgId(String msgId) { this.id = msgId; }
    public String getMsgSourceId() { return sessionId; }
    public String getFromId() { return fromUserId; }
    public String getType() {
        return chatType != null && chatType == 1 ? "group" : "friend";
    }
    public void setType(String type) {
        this.chatType = "group".equals(type) ? 1 : 0;
    }
    public String getMsgReceiveType() { return null; }
    public Integer getMsgSourceType() { return null; }
    public boolean isWithdrawn() {
        return withdrawTime != null || (status != null && status == 1);
    }
    public Long getTimestamp() { return createTime != null ? createTime.toEpochSecond(java.time.ZoneOffset.ofHours(8)) * 1000 : null; }
    public void setTimestamp(Long timestamp) {
        if (timestamp != null) {
            this.createTime = java.time.LocalDateTime.ofEpochSecond(timestamp / 1000, 0, java.time.ZoneOffset.ofHours(8));
        }
    }
    /**
     * 已读状态：0=未读，1=已读。
     * <p>
     * 20260902-修复：原本这里硬编码返回 null，后端给前端的 readState 永远是空，
     * 前端两处各自猜语义（一处判 {@code === 1}、一处判 {@code === '0'}），已读判定互相打架。
     * 现由仓储从 im_message.is_read 映射真实值，前端统一按 {@code readState === 1} 判已读。
     */
    public Integer getReadState() { return readState != null ? readState : 0; }
    public void setReadState(Integer readState) { this.readState = readState; }
    public boolean isMine(String userId) {
        return fromUserId != null && fromUserId.equals(userId);
    }
    public void markAsRead() { this.readState = 1; }
    public void withdraw() {
        this.status = 1;
        if (this.withdrawTime == null) {
            this.withdrawTime = java.time.LocalDateTime.now();
        }
    }
    public void delete() { this.status = 1; }

    /**
     * 判断消息是否在撤回时限内
     * @param userId 当前用户ID（用于检查是否是发送者）
     * @return true=可撤回，false=已超过时限或无权限
     */
    public boolean canRecall(String userId) {
        if (fromUserId == null || !fromUserId.equals(userId)) {
            return false;
        }
        if (status != null && status == 1) {
            return false;
        }
        if (createTime == null) {
            return false;
        }
        long elapsedSeconds = java.time.Duration.between(createTime, java.time.LocalDateTime.now()).getSeconds();
        return elapsedSeconds <= getRecallDays();
    }
}
