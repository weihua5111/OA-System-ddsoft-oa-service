package org.flowengine.community.domain.model.community.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 社区用户聚合根
 * <p>
 * 社区用户是社区模块的聚合根，包含用户的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class CommunityUser {

    private Long id;
    private String userId;
    private String userName;
    private String userPhoto;
    private Integer followCount;
    private Integer fansCount;
    private Integer articleCount;
    private Integer likeCount;
    private Integer commentCount;
    private LocalDateTime createTime;
    private String tenantCode;

    public CommunityUser() {
    }

    public CommunityUser(Long id) {
        this.id = Objects.requireNonNull(id, "社区用户ID不能为空");
    }

    public CommunityUser(String userId) {
        this.userId = Objects.requireNonNull(userId, "用户ID不能为空");
    }

    public static CommunityUser create(String userId, String userName, String userPhoto) {
        CommunityUser user = new CommunityUser();
        user.userId = userId;
        user.userName = userName;
        user.userPhoto = userPhoto;
        user.followCount = 0;
        user.fansCount = 0;
        user.articleCount = 0;
        user.likeCount = 0;
        user.commentCount = 0;
        return user;
    }

    public void incrementFollow() {
        if (this.followCount == null) {
            this.followCount = 0;
        }
        this.followCount++;
    }

    public void decrementFollow() {
        if (this.followCount != null && this.followCount > 0) {
            this.followCount--;
        }
    }

    public void incrementFans() {
        if (this.fansCount == null) {
            this.fansCount = 0;
        }
        this.fansCount++;
    }

    public void decrementFans() {
        if (this.fansCount != null && this.fansCount > 0) {
            this.fansCount--;
        }
    }

    public void incrementArticle() {
        if (this.articleCount == null) {
            this.articleCount = 0;
        }
        this.articleCount++;
    }

    public void incrementLike() {
        if (this.likeCount == null) {
            this.likeCount = 0;
        }
        this.likeCount++;
    }

    public void incrementComment() {
        if (this.commentCount == null) {
            this.commentCount = 0;
        }
        this.commentCount++;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserPhoto() { return userPhoto; }
    public void setUserPhoto(String userPhoto) { this.userPhoto = userPhoto; }
    public Integer getFollowCount() { return followCount; }
    public void setFollowCount(Integer followCount) { this.followCount = followCount; }
    public Integer getFansCount() { return fansCount; }
    public void setFansCount(Integer fansCount) { this.fansCount = fansCount; }
    public Integer getArticleCount() { return articleCount; }
    public void setArticleCount(Integer articleCount) { this.articleCount = articleCount; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public Integer getCommentCount() { return commentCount; }
    public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
}
