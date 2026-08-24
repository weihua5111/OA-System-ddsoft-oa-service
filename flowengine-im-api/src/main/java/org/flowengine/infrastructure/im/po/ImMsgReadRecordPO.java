package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 20260328-ChenWeihua-Add, IM Message Read Record PO for im_msg_read_record table
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full - getter/setter
 */
@TableName("im_msg_read_record")
public class ImMsgReadRecordPO {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;
    private String msgId;
    private String userId;
    private String userName;
    private String userAvatar;
    private LocalDateTime readTime;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMsgId() { return msgId; }
    public void setMsgId(String msgId) { this.msgId = msgId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserAvatar() { return userAvatar; }
    public void setUserAvatar(String userAvatar) { this.userAvatar = userAvatar; }
    public LocalDateTime getReadTime() { return readTime; }
    public void setReadTime(LocalDateTime readTime) { this.readTime = readTime; }
}