package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 发布微博 DTO
 */
@Schema(description = "发布微博")
public class WeiboPublishDTO {

    /** 微博内容（必填，最多 2000 字） */
    @NotBlank(message = "内容不能为空")
    @Size(max = 2000, message = "内容不能超过 2000 字")
    @Schema(description = "微博内容")
    private String content;

    /** 图片URL列表（JSON数组，最多 9 张） */
    @Schema(description = "图片URL列表")
    private String imageUrls;

    /** 视频URL */
    @Schema(description = "视频URL")
    private String videoUrl;

    /** 话题ID（可选） */
    @Schema(description = "话题ID")
    private String topicId;

    /** 话题名称（可选，如 #热议话题#） */
    @Schema(description = "话题名称")
    private String topicName;

    /** @用户ID列表（逗号分隔） */
    @Schema(description = "@用户ID列表")
    private String atUserIds;

    /** @用户名列表 */
    @Schema(description = "@用户名列表")
    private String atUserNames;

    /** 位置信息 */
    @Schema(description = "位置信息")
    private String location;

    /** 转发原微博ID（可选） */
    @Schema(description = "转发原微博ID")
    private Long forwardId;

    public WeiboPublishDTO() {
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getImageUrls() {
        return imageUrls;
    }

    public void setImageUrls(String imageUrls) {
        this.imageUrls = imageUrls;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public String getTopicId() {
        return topicId;
    }

    public void setTopicId(String topicId) {
        this.topicId = topicId;
    }

    public String getTopicName() {
        return topicName;
    }

    public void setTopicName(String topicName) {
        this.topicName = topicName;
    }

    public String getAtUserIds() {
        return atUserIds;
    }

    public void setAtUserIds(String atUserIds) {
        this.atUserIds = atUserIds;
    }

    public String getAtUserNames() {
        return atUserNames;
    }

    public void setAtUserNames(String atUserNames) {
        this.atUserNames = atUserNames;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Long getForwardId() {
        return forwardId;
    }

    public void setForwardId(Long forwardId) {
        this.forwardId = forwardId;
    }
}
