package org.flowengine.admin.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工资条DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "工资条信息")
public class WageDTO {

    @Schema(description = "工资条ID")
    private String id;

    @Schema(description = "工资条编号")
    private String wageNo;

    @Schema(description = "工资条标题")
    private String title;

    @Schema(description = "工资月份")
    private LocalDate wageMonth;

    @Schema(description = "员工人数")
    private Integer totalCount;

    @Schema(description = "工资总额")
    private BigDecimal totalAmount;

    @Schema(description = "状态 0-草稿 1-已发布")
    private String status;

    @Schema(description = "发布时间")
    private LocalDateTime publishTime;

    @Schema(description = "发布人ID")
    private String publishBy;

    @Schema(description = "发布人姓名")
    private String publishByName;

    @Schema(description = "发布说明")
    private String description;

    @Schema(description = "附件JSON")
    private String attachments;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    public WageDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getWageNo() { return wageNo; }
    public void setWageNo(String wageNo) { this.wageNo = wageNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public LocalDate getWageMonth() { return wageMonth; }
    public void setWageMonth(LocalDate wageMonth) { this.wageMonth = wageMonth; }

    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getPublishTime() { return publishTime; }
    public void setPublishTime(LocalDateTime publishTime) { this.publishTime = publishTime; }

    public String getPublishBy() { return publishBy; }
    public void setPublishBy(String publishBy) { this.publishBy = publishBy; }

    public String getPublishByName() { return publishByName; }
    public void setPublishByName(String publishByName) { this.publishByName = publishByName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}