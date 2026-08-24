package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ImReplyContent - Reply Content Aggregate Root
 *
 * @author 陈伟华
 */
public class ImReplyContent implements Serializable {

    private static final long serialVersionUID = 1L;

    private String contentId;
    private String assistantId;
    private String contentTitle;
    private String contentBody;
    private String contentType;
    private String contentTags;
    private String contentCategory;
    private String keywords;
    private Integer priority;
    private Integer useCount;
    private Integer likeCount;
    private Integer dislikeCount;
    private BigDecimal avgScore;
    private BigDecimal totalScore;
    private Integer ratingCount;
    private Integer isEnabled;
    private Integer isHotspot;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public ImReplyContent() {
    }

    public ImReplyContent(String contentId, String assistantId, String contentTitle,
            String contentBody, String contentType, String contentTags, String contentCategory,
            String keywords, Integer priority, Integer useCount, Integer likeCount,
            Integer dislikeCount, BigDecimal avgScore, BigDecimal totalScore, Integer ratingCount,
            Integer isEnabled, Integer isHotspot, String createBy, LocalDateTime createTime,
            String updateBy, LocalDateTime updateTime, Integer delFlag) {
        this.contentId = contentId;
        this.assistantId = assistantId;
        this.contentTitle = contentTitle;
        this.contentBody = contentBody;
        this.contentType = contentType;
        this.contentTags = contentTags;
        this.contentCategory = contentCategory;
        this.keywords = keywords;
        this.priority = priority;
        this.useCount = useCount;
        this.likeCount = likeCount;
        this.dislikeCount = dislikeCount;
        this.avgScore = avgScore;
        this.totalScore = totalScore;
        this.ratingCount = ratingCount;
        this.isEnabled = isEnabled;
        this.isHotspot = isHotspot;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    public String getContentId() {
        return contentId;
    }

    public void setContentId(String contentId) {
        this.contentId = contentId;
    }

    public String getAssistantId() {
        return assistantId;
    }

    public void setAssistantId(String assistantId) {
        this.assistantId = assistantId;
    }

    public String getContentTitle() {
        return contentTitle;
    }

    public void setContentTitle(String contentTitle) {
        this.contentTitle = contentTitle;
    }

    public String getContentBody() {
        return contentBody;
    }

    public void setContentBody(String contentBody) {
        this.contentBody = contentBody;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getContentTags() {
        return contentTags;
    }

    public void setContentTags(String contentTags) {
        this.contentTags = contentTags;
    }

    public String getContentCategory() {
        return contentCategory;
    }

    public void setContentCategory(String contentCategory) {
        this.contentCategory = contentCategory;
    }

    public String getKeywords() {
        return keywords;
    }

    public void setKeywords(String keywords) {
        this.keywords = keywords;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Integer getUseCount() {
        return useCount;
    }

    public void setUseCount(Integer useCount) {
        this.useCount = useCount;
    }

    public Integer getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(Integer likeCount) {
        this.likeCount = likeCount;
    }

    public Integer getDislikeCount() {
        return dislikeCount;
    }

    public void setDislikeCount(Integer dislikeCount) {
        this.dislikeCount = dislikeCount;
    }

    public BigDecimal getAvgScore() {
        return avgScore;
    }

    public void setAvgScore(BigDecimal avgScore) {
        this.avgScore = avgScore;
    }

    public BigDecimal getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(BigDecimal totalScore) {
        this.totalScore = totalScore;
    }

    public Integer getRatingCount() {
        return ratingCount;
    }

    public void setRatingCount(Integer ratingCount) {
        this.ratingCount = ratingCount;
    }

    public Integer getIsEnabled() {
        return isEnabled;
    }

    public void setIsEnabled(Integer isEnabled) {
        this.isEnabled = isEnabled;
    }

    public Integer getIsHotspot() {
        return isHotspot;
    }

    public void setIsHotspot(Integer isHotspot) {
        this.isHotspot = isHotspot;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }
}
