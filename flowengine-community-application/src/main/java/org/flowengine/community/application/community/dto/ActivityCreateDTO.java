package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 活动创建DTO
 */
@Schema(description = "活动创建")
public class ActivityCreateDTO {

    /** 活动ID（编辑时传入） */
    @Schema(description = "活动ID")
    private Long id;

    /** 活动标题 */
    @NotBlank(message = "活动标题不能为空")
    @Schema(description = "活动标题")
    private String title;

    /** 活动内容 */
    @Schema(description = "活动内容")
    private String content;

    /** 封面图 */
    @Schema(description = "封面图")
    private String coverUrl;

    /** 开始时间 */
    @NotNull(message = "开始时间不能为空")
    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    /** 结束时间 */
    @NotNull(message = "结束时间不能为空")
    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    /** 活动地点 */
    @Schema(description = "活动地点")
    private String location;

    /** 最大参与人数：0为不限制 */
    @Schema(description = "最大参与人数")
    private Integer maxParticipants;

    /** 活动类型 */
    @Schema(description = "活动类型")
    private String activityType;

    /** 活动状态 */
    @Schema(description = "活动状态")
    private String status;

    /** 是否有奖励：0无奖励 1有奖励 */
    @Schema(description = "是否有奖励")
    private String isAward;

    /** 奖励内容 */
    @Schema(description = "奖励内容")
    private String awardContent;

    public ActivityCreateDTO() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Integer getMaxParticipants() {
        return maxParticipants;
    }

    public void setMaxParticipants(Integer maxParticipants) {
        this.maxParticipants = maxParticipants;
    }

    public String getActivityType() {
        return activityType;
    }

    public void setActivityType(String activityType) {
        this.activityType = activityType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getIsAward() {
        return isAward;
    }

    public void setIsAward(String isAward) {
        this.isAward = isAward;
    }

    public String getAwardContent() {
        return awardContent;
    }

    public void setAwardContent(String awardContent) {
        this.awardContent = awardContent;
    }
}
