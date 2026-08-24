package org.flowengine.im.domain.model.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM邮件发送记录领域实体
 *
 * @author 陈伟华
 */
public class ImMailCompose implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "0";
    public static final String STATUS_SENT = "1";
    public static final String READ_NO = "0";
    public static final String READ_YES = "1";

    private Long id;
    private Long mailId;
    private Long senderId;
    private String senderName;
    private Long receiverId;
    private String receiverName;
    private String receiverIds;
    private String status;
    private String readStatus;
    private LocalDateTime sendTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;

    public ImMailCompose() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMailId() { return mailId; }
    public void setMailId(Long mailId) { this.mailId = mailId; }
    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getReceiverIds() { return receiverIds; }
    public void setReceiverIds(String receiverIds) { this.receiverIds = receiverIds; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReadStatus() { return readStatus; }
    public void setReadStatus(String readStatus) { this.readStatus = readStatus; }
    public LocalDateTime getSendTime() { return sendTime; }
    public void setSendTime(LocalDateTime sendTime) { this.sendTime = sendTime; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
