package org.flowengine.community.domain.model.community.aggregate;

import org.flowengine.community.domain.model.community.value.ArticleStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 文章聚合根
 * <p>
 * 文章是社区模块的核心聚合根，包含文章的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class Article {

    private Long id;
    private String title;
    private String content;
    private String moduleId;
    private String columnId;
    private String classId;
    private String userId;
    private String userName;
    private String userPhoto;
    private ArticleStatus status;
    private Integer viewCount;
    private Integer likeCount;
    private Integer commentCount;
    private Integer shareCount;
    private Integer collectCount;
    private Boolean pinned;
    private Boolean elite;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public Article() {
    }

    public Article(Long id) {
        this.id = Objects.requireNonNull(id, "文章ID不能为空");
    }

    public static Article create(String title, String content, String moduleId,
                                  String columnId, String classId,
                                  String userId, String userName, String userPhoto) {
        Article article = new Article();
        article.title = title;
        article.content = content;
        article.moduleId = moduleId;
        article.columnId = columnId;
        article.classId = classId;
        article.userId = userId;
        article.userName = userName;
        article.userPhoto = userPhoto;
        article.status = ArticleStatus.PENDING;
        article.viewCount = 0;
        article.likeCount = 0;
        article.commentCount = 0;
        article.shareCount = 0;
        article.collectCount = 0;
        article.pinned = false;
        article.elite = false;
        return article;
    }

    public void approve(String auditorId) {
        this.status = ArticleStatus.APPROVED;
        this.updateBy = auditorId;
        this.updateTime = LocalDateTime.now();
    }

    public void reject(String auditorId) {
        this.status = ArticleStatus.REJECTED;
        this.updateBy = auditorId;
        this.updateTime = LocalDateTime.now();
    }

    public void pin(String operatorId) {
        this.pinned = true;
        this.updateBy = operatorId;
        this.updateTime = LocalDateTime.now();
    }

    public void unpin(String operatorId) {
        this.pinned = false;
        this.updateBy = operatorId;
        this.updateTime = LocalDateTime.now();
    }

    public void markElite(String operatorId) {
        this.elite = true;
        this.updateBy = operatorId;
        this.updateTime = LocalDateTime.now();
    }

    public void unmarkElite(String operatorId) {
        this.elite = false;
        this.updateBy = operatorId;
        this.updateTime = LocalDateTime.now();
    }

    public void like(String operatorId) {
        this.likeCount++;
    }

    public void unlike(String operatorId) {
        if (this.likeCount > 0) {
            this.likeCount--;
        }
    }

    public void share(String operatorId) {
        this.shareCount++;
    }

    public boolean canDelete(String operatorId) {
        return this.userId.equals(operatorId);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getModuleId() { return moduleId; }
    public void setModuleId(String moduleId) { this.moduleId = moduleId; }
    public String getColumnId() { return columnId; }
    public void setColumnId(String columnId) { this.columnId = columnId; }
    public String getClassId() { return classId; }
    public void setClassId(String classId) { this.classId = classId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserPhoto() { return userPhoto; }
    public void setUserPhoto(String userPhoto) { this.userPhoto = userPhoto; }
    public ArticleStatus getStatus() { return status; }
    public void setStatus(ArticleStatus status) { this.status = status; }
    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public Integer getCommentCount() { return commentCount; }
    public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
    public Integer getShareCount() { return shareCount; }
    public void setShareCount(Integer shareCount) { this.shareCount = shareCount; }
    public Integer getCollectCount() { return collectCount; }
    public void setCollectCount(Integer collectCount) { this.collectCount = collectCount; }
    public Boolean getPinned() { return pinned; }
    public void setPinned(Boolean pinned) { this.pinned = pinned; }
    public Boolean getElite() { return elite; }
    public void setElite(Boolean elite) { this.elite = elite; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
