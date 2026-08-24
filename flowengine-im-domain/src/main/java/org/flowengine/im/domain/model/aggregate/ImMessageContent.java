package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImMessageContent - Instant Message Content Aggregate Root
 *
 * @author 陈伟华
 */
public class ImMessageContent implements Serializable {

    private static final long serialVersionUID = 1L;

    private String msgId;
    private String fromId;
    private String toUserId;
    private String msgSourceId;
    private String type;
    private String content;
    private String contentType;
    private LocalDateTime timestamp;
    private Integer readState;
    private Integer msgReceiveType;
    private Integer msgSourceType;
    private String isShow;
    private LocalDateTime createDate;
    private String replyCid;
    private String replyContent;

    public ImMessageContent() {
    }

    public ImMessageContent(String msgId, String fromId, String toUserId, String msgSourceId,
            String type, String content, String contentType, LocalDateTime timestamp,
            Integer readState, Integer msgReceiveType, Integer msgSourceType, String isShow,
            LocalDateTime createDate, String replyCid, String replyContent) {
        this.msgId = msgId;
        this.fromId = fromId;
        this.toUserId = toUserId;
        this.msgSourceId = msgSourceId;
        this.type = type;
        this.content = content;
        this.contentType = contentType;
        this.timestamp = timestamp;
        this.readState = readState;
        this.msgReceiveType = msgReceiveType;
        this.msgSourceType = msgSourceType;
        this.isShow = isShow;
        this.createDate = createDate;
        this.replyCid = replyCid;
        this.replyContent = replyContent;
    }

    public String getMsgId() {
        return msgId;
    }

    public void setMsgId(String msgId) {
        this.msgId = msgId;
    }

    public String getFromId() {
        return fromId;
    }

    public void setFromId(String fromId) {
        this.fromId = fromId;
    }

    public String getToUserId() {
        return toUserId;
    }

    public void setToUserId(String toUserId) {
        this.toUserId = toUserId;
    }

    public String getMsgSourceId() {
        return msgSourceId;
    }

    public void setMsgSourceId(String msgSourceId) {
        this.msgSourceId = msgSourceId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public Integer getReadState() {
        return readState;
    }

    public void setReadState(Integer readState) {
        this.readState = readState;
    }

    public Integer getMsgReceiveType() {
        return msgReceiveType;
    }

    public void setMsgReceiveType(Integer msgReceiveType) {
        this.msgReceiveType = msgReceiveType;
    }

    public Integer getMsgSourceType() {
        return msgSourceType;
    }

    public void setMsgSourceType(Integer msgSourceType) {
        this.msgSourceType = msgSourceType;
    }

    public String getIsShow() {
        return isShow;
    }

    public void setIsShow(String isShow) {
        this.isShow = isShow;
    }

    public LocalDateTime getCreateDate() {
        return createDate;
    }

    public void setCreateDate(LocalDateTime createDate) {
        this.createDate = createDate;
    }

    public String getReplyCid() {
        return replyCid;
    }

    public void setReplyCid(String replyCid) {
        this.replyCid = replyCid;
    }

    public String getReplyContent() {
        return replyContent;
    }

    public void setReplyContent(String replyContent) {
        this.replyContent = replyContent;
    }
}
