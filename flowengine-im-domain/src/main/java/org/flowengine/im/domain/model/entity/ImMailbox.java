package org.flowengine.im.domain.model.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM邮件收件箱领域实体
 *
 * @author 陈伟华
 */
public class ImMailbox implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String READ_NO = "0";
    public static final String READ_YES = "1";

    private Long id;
    private Long mailId;
    private Long receiverId;
    private String receiverName;
    private String receiverAvatar;

    /**
     * 邮件标题冗余列。
     * <p>20261017：收件箱列表只按 receiver_id 查询，若不带标题前端就得逐条再查 im_mail，
     * 一个列表页放大成 N+1 次请求，故在投递时冗余一份；im_mail 仍是正文唯一真源。
     */
    private String title;

    /**
     * 邮件摘要冗余列。
     * <p>20261017：与 {@link #title} 同因，投递时由 im_mail.overview 或正文截断生成。
     */
    private String overview;

    private String readStatus;
    private LocalDateTime readTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;

    public ImMailbox() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMailId() { return mailId; }
    public void setMailId(Long mailId) { this.mailId = mailId; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getReceiverAvatar() { return receiverAvatar; }
    public void setReceiverAvatar(String receiverAvatar) { this.receiverAvatar = receiverAvatar; }
    // title/overview 的取值理由见字段注释；Mapper 的 INSERT/SELECT 已按这两个属性映射列，
    // 缺少访问器时 MyBatis 取不到值、ImMailServiceImpl 投递时也无从写入
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOverview() { return overview; }
    public void setOverview(String overview) { this.overview = overview; }
    public String getReadStatus() { return readStatus; }
    public void setReadStatus(String readStatus) { this.readStatus = readStatus; }
    public LocalDateTime getReadTime() { return readTime; }
    public void setReadTime(LocalDateTime readTime) { this.readTime = readTime; }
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
