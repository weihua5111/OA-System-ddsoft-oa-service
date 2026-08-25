package org.flowengine.notice.domain.model.notice.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 通知公告聚合根
 * 负责管理通知公告的完整生命周期
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class Notice {

    private String noticeId;
    private String noticeTitle;
    private String noticeContent;
    private String noticeType;
    private String noticeLevel;
    private Integer priority;
    private String categoryCode;
    private String targetType;
    private String targetIds;
    private String coverImage;
    private String attachmentUrls;
    private String authorName;
    private Long authorId;
    private LocalDateTime publishTime;
    private LocalDateTime invalidTime;
    private Integer viewCount;
    private Integer status;
    private Integer isTop;
    private Integer isRecommend;
    private Integer isDeleted;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
    private List<String> tagList;

    public Notice() {
        this.viewCount = 0;
        this.status = 0;
        this.isTop = 0;
        this.isRecommend = 0;
        this.isDeleted = 0;
        this.priority = 5;
        this.tagList = new ArrayList<>();
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    public String getNoticeId() {
        return noticeId;
    }

    public LocalDateTime getPublishTime() {
        return publishTime;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
        this.updateTime = LocalDateTime.now();
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建通知公告
     */
    public static Notice create(String noticeTitle, String noticeContent, String noticeType,
                                String categoryCode, Long authorId, String authorName, String tenantId) {
        validateNoticeTitle(noticeTitle);
        validateNoticeContent(noticeContent);

        Notice notice = new Notice();
        notice.noticeId = UUID.randomUUID().toString().replace("-", "");
        notice.noticeTitle = noticeTitle;
        notice.noticeContent = noticeContent;
        notice.noticeType = noticeType;
        notice.categoryCode = categoryCode;
        notice.authorId = authorId;
        notice.authorName = authorName;
        notice.tenantId = tenantId;
        notice.createTime = LocalDateTime.now();
        notice.updateTime = LocalDateTime.now();

        return notice;
    }

    /**
     * 发布公告
     */
    public void publish() {
        if (this.noticeTitle == null || this.noticeTitle.trim().isEmpty()) {
            throw new IllegalStateException("公告标题不能为空");
        }
        if (this.noticeContent == null || this.noticeContent.trim().isEmpty()) {
            throw new IllegalStateException("公告内容不能为空");
        }
        this.status = 1;
        this.publishTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 撤回公告
     */
    public void withdraw() {
        if (this.status != 1) {
            throw new IllegalStateException("只有已发布的公告才能撤回");
        }
        this.status = 2;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 下架公告
     */
    public void offline() {
        this.status = 3;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 重新发布
     */
    public void republish() {
        if (this.status != 2 && this.status != 3) {
            throw new IllegalStateException("只有已撤回或已下架的公告才能重新发布");
        }
        this.status = 1;
        this.publishTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 置顶公告
     */
    public void setTop(boolean top) {
        this.isTop = top ? 1 : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置推荐
     */
    public void setRecommend(boolean recommend) {
        this.isRecommend = recommend ? 1 : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置优先级
     */
    public void setPriority(Integer priority) {
        if (priority == null || priority < 1 || priority > 10) {
            throw new IllegalArgumentException("优先级必须在1-10之间");
        }
        this.priority = priority;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置失效时间
     */
    public void setInvalidTime(LocalDateTime invalidTime) {
        if (invalidTime != null && invalidTime.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("失效时间不能早于当前时间");
        }
        this.invalidTime = invalidTime;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置目标范围
     */
    public void setTarget(String targetType, String targetIds) {
        this.targetType = targetType;
        this.targetIds = targetIds;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 增加浏览次数
     */
    public void incrementViewCount() {
        this.viewCount++;
    }

    /**
     * 添加标签
     */
    public void addTag(String tag) {
        if (tag != null && !tag.trim().isEmpty() && !this.tagList.contains(tag)) {
            this.tagList.add(tag);
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 移除标签
     */
    public void removeTag(String tag) {
        if (this.tagList.remove(tag)) {
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 更新内容
     */
    public void updateContent(String noticeTitle, String noticeContent) {
        if (this.status == 1) {
            throw new IllegalStateException("已发布的公告不允许直接修改内容，请先下架");
        }
        if (noticeTitle != null && !noticeTitle.trim().isEmpty()) {
            this.noticeTitle = noticeTitle;
        }
        if (noticeContent != null) {
            this.noticeContent = noticeContent;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否已发布
     */
    public boolean isPublished() {
        return this.status == 1;
    }

    /**
     * 是否已撤回
     */
    public boolean isWithdrawn() {
        return this.status == 2;
    }

    /**
     * 是否已下架
     */
    public boolean isOffline() {
        return this.status == 3;
    }

    /**
     * 是否已过期
     */
    public boolean isExpired() {
        if (this.invalidTime == null) {
            return false;
        }
        return LocalDateTime.now().isAfter(this.invalidTime);
    }

    /**
     * 是否已删除
     */
    public boolean isDeleted() {
        return this.isDeleted == 1;
    }

    /**
     * 标记删除
     */
    public void markDeleted() {
        this.isDeleted = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 校验公告标题
     */
    private static void validateNoticeTitle(String noticeTitle) {
        if (noticeTitle == null || noticeTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("公告标题不能为空");
        }
        if (noticeTitle.length() > 200) {
            throw new IllegalArgumentException("公告标题不能超过200个字符");
        }
    }

    /**
     * 校验公告内容
     */
    private static void validateNoticeContent(String noticeContent) {
        if (noticeContent == null || noticeContent.trim().isEmpty()) {
            throw new IllegalArgumentException("公告内容不能为空");
        }
    }
}
