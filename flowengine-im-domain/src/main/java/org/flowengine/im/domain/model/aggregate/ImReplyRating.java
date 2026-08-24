package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.RatingType;
import org.flowengine.im.domain.model.value.TargetType;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ImReplyRating - Reply Rating Aggregate Root
 * <p>
 * Domain entity representing a user's rating (LIKE/DISLIKE) on a target.
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public class ImReplyRating implements Serializable {

    private static final long serialVersionUID = 1L;

    private String ratingId;
    private Long userId;
    private TargetType targetType;
    private String targetId;
    private RatingType ratingType;
    private String ratingContent;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public ImReplyRating() {
    }

    public ImReplyRating(String ratingId, Long userId, TargetType targetType, String targetId,
                         RatingType ratingType, String ratingContent, String createBy,
                         LocalDateTime createTime, String updateBy, LocalDateTime updateTime,
                         Integer delFlag) {
        this.ratingId = ratingId;
        this.userId = userId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.ratingType = ratingType;
        this.ratingContent = ratingContent;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    public static ImReplyRating create(Long userId, TargetType targetType, String targetId,
                                       RatingType ratingType, String createBy) {
        ImReplyRating rating = new ImReplyRating();
        rating.ratingId = java.util.UUID.randomUUID().toString().replace("-", "");
        rating.userId = userId;
        rating.targetType = targetType;
        rating.targetId = targetId;
        rating.ratingType = ratingType;
        rating.createBy = createBy;
        rating.createTime = LocalDateTime.now();
        rating.delFlag = 0;
        return rating;
    }

    public void updateRatingType(RatingType newType, String updateBy) {
        this.ratingType = newType;
        this.updateBy = updateBy;
        this.updateTime = LocalDateTime.now();
    }

    public void updateContent(String content, String updateBy) {
        this.ratingContent = content;
        this.updateBy = updateBy;
        this.updateTime = LocalDateTime.now();
    }

    public void markDeleted(String updateBy) {
        this.delFlag = 1;
        this.updateBy = updateBy;
        this.updateTime = LocalDateTime.now();
    }

    public boolean isLike() {
        return ratingType != null && ratingType.isLike();
    }

    public boolean isDislike() {
        return ratingType != null && ratingType.isDislike();
    }

    public boolean isActive() {
        return delFlag == null || delFlag == 0;
    }

    public String getRatingId() {
        return ratingId;
    }

    public void setRatingId(String ratingId) {
        this.ratingId = ratingId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public TargetType getTargetType() {
        return targetType;
    }

    public void setTargetType(TargetType targetType) {
        this.targetType = targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public RatingType getRatingType() {
        return ratingType;
    }

    public void setRatingType(RatingType ratingType) {
        this.ratingType = ratingType;
    }

    public String getRatingContent() {
        return ratingContent;
    }

    public void setRatingContent(String ratingContent) {
        this.ratingContent = ratingContent;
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
