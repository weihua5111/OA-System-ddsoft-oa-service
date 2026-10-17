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

    /**
     * 邮件标题冗余列。
     * <p>20261017：发件箱/草稿箱列表只按 sender_id 查询，不带标题前端就得逐条再查 im_mail，
     * 一个列表页放大成 N+1 次请求，故在写入时冗余一份；im_mail 仍是正文唯一真源。
     */
    private String title;

    /**
     * 邮件摘要冗余列。
     * <p>20261017：与 {@link #title} 同因，写入时由 im_mail.overview 或正文截断生成。
     */
    private String overview;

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
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOverview() { return overview; }
    public void setOverview(String overview) { this.overview = overview; }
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
