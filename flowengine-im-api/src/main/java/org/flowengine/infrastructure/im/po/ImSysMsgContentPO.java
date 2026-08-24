package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 20260328-ChenWeihua-Add, IM System Message Content PO for im_sys_msg_content table
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full - getter/setter
 */
@TableName("im_sys_msg_content")
public class ImSysMsgContentPO {

    @TableId(value = "msg_id", type = IdType.INPUT)
    private String msgId;
    private String userId;
    private String toUserId;
    private Integer titleId;
    private String title;
    private String content;
    private String contentUrl;
    private String contentType;
    private LocalDateTime timestamp;
    private Integer readState;
    private Integer msgReceiveType;
    private String logId;

    public String getMsgId() { return msgId; }
    public void setMsgId(String msgId) { this.msgId = msgId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getToUserId() { return toUserId; }
    public void setToUserId(String toUserId) { this.toUserId = toUserId; }
    public Integer getTitleId() { return titleId; }
    public void setTitleId(Integer titleId) { this.titleId = titleId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public Integer getReadState() { return readState; }
    public void setReadState(Integer readState) { this.readState = readState; }
    public Integer getMsgReceiveType() { return msgReceiveType; }
    public void setMsgReceiveType(Integer msgReceiveType) { this.msgReceiveType = msgReceiveType; }
    public String getLogId() { return logId; }
    public void setLogId(String logId) { this.logId = logId; }
}